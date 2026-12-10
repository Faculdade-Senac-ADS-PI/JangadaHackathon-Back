package br.com.caderneta.produtos;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.caderneta.core.Campos;
import br.com.caderneta.core.ErroApi;
import br.com.caderneta.core.Validador;

/** Cadastro da tabela de preços. Toda consulta é filtrada pela loja: produto de outra loja "não existe". */
@Service
public class ProdutoService {

    static final long PRECO_MAXIMO = 100_000_000L;
    static final int MAXIMO_POR_IMPORTACAO = 1000;
    static final String JA_EXISTE = "Esse produto já está na tabela. Mude o preço dele em vez de criar outro.";

    private final ProdutoRepository produtos;

    public ProdutoService(ProdutoRepository produtos) {
        this.produtos = produtos;
    }

    /** Campos já validados de um produto. */
    private record Dados(String nome, String variante, long preco) {
    }

    @Transactional(readOnly = true)
    public List<ProdutoResponse> listar(UUID lojaId) {
        return produtos.listarDaLoja(lojaId).stream().map(ProdutoResponse::de).toList();
    }

    @Transactional
    public ProdutoResponse criar(UUID lojaId, Map<String, Object> corpo) {
        Validador v = new Validador();
        Dados d = ler(v, "", corpo);
        v.lancarSeHouverErros();

        if (acharIgual(produtos.listarDaLoja(lojaId), d.nome(), d.variante(), null) != null) {
            throw ErroApi.conflito(JA_EXISTE);
        }
        return ProdutoResponse.de(produtos.saveAndFlush(new Produto(lojaId, d.nome(), d.variante(), d.preco())));
    }

    /** Troca nome, variante e/ou preço. Campo não enviado fica como está. */
    @Transactional
    public ProdutoResponse atualizar(UUID lojaId, UUID id, Map<String, Object> corpo) {
        Produto produto = buscar(lojaId, id);
        Validador v = new Validador();
        String nome = corpo.containsKey("nome")
                ? Campos.texto(v, "nome", corpo.get("nome"), 60, true) : produto.getNome();
        String variante = corpo.containsKey("variante")
                ? Campos.texto(v, "variante", corpo.get("variante"), 30, false) : produto.getVariante();
        Long preco = corpo.containsKey("preco") ? preco(v, "preco", corpo.get("preco")) : produto.getPreco();
        v.lancarSeHouverErros();

        if (acharIgual(produtos.listarDaLoja(lojaId), nome, variante, id) != null) {
            throw ErroApi.conflito(JA_EXISTE);
        }
        produto.alterar(nome, variante, preco);
        produtos.flush();
        return ProdutoResponse.de(produto);
    }

    @Transactional
    public void remover(UUID lojaId, UUID id) {
        produtos.delete(buscar(lojaId, id));
    }

    /**
     * Importa as linhas de uma planilha. Tudo ou nada: se uma linha estiver errada, nada é salvo e o erro
     * diz qual linha (ex.: "itens[3].preco"). Linhas repetidas na própria planilha valem pela última.
     */
    @Transactional
    public ImportacaoResponse importar(UUID lojaId, Map<String, Object> corpo) {
        if (!(corpo.get("itens") instanceof List<?> itens) || itens.isEmpty()) {
            throw ErroApi.validacao(Map.of("itens", List.of("Mande ao menos um produto.")));
        }
        if (itens.size() > MAXIMO_POR_IMPORTACAO) {
            throw ErroApi.validacao(Map.of("itens",
                    List.of("Mande no máximo " + MAXIMO_POR_IMPORTACAO + " produtos de uma vez.")));
        }

        Validador v = new Validador();
        List<Dados> linhas = new ArrayList<>();
        for (int i = 0; i < itens.size(); i++) {
            String prefixo = "itens[" + i + "].";
            if (itens.get(i) instanceof Map<?, ?> item) {
                linhas.add(ler(v, prefixo, item));
            } else {
                v.erro("itens[" + i + "]", "Não é um produto válido.");
            }
        }
        v.lancarSeHouverErros();

        List<Produto> existentes = new ArrayList<>(produtos.listarDaLoja(lojaId));
        Set<UUID> criados = new HashSet<>();
        Set<UUID> atualizados = new HashSet<>();
        for (Dados d : linhas) {
            Produto igual = acharIgual(existentes, d.nome(), d.variante(), null);
            if (igual == null) {
                Produto novo = produtos.save(new Produto(lojaId, d.nome(), d.variante(), d.preco()));
                existentes.add(novo);
                criados.add(novo.getId());
            } else if (igual.getPreco() != d.preco() || !igual.getNome().equals(d.nome())
                    || !igual.getVariante().equals(d.variante())) {
                igual.alterar(d.nome(), d.variante(), d.preco());
                if (!criados.contains(igual.getId())) {
                    atualizados.add(igual.getId()); // linha repetida de um produto novo não conta como troca
                }
            }
        }
        produtos.flush();
        return new ImportacaoResponse(criados.size(), atualizados.size(), listar(lojaId));
    }

    private Dados ler(Validador v, String prefixo, Map<?, ?> corpo) {
        String nome = Campos.texto(v, prefixo + "nome", corpo.get("nome"), 60, true);
        String variante = Campos.texto(v, prefixo + "variante", corpo.get("variante"), 30, false);
        Long preco = preco(v, prefixo + "preco", corpo.get("preco"));
        return new Dados(nome, variante, preco == null ? 0 : preco);
    }

    private static Long preco(Validador v, String campo, Object bruto) {
        Long preco = Campos.inteiro(v, campo, bruto);
        if (preco != null && (preco <= 0 || preco > PRECO_MAXIMO)) {
            v.erro(campo, "O preço precisa ser maior que zero e no máximo R$ 1.000.000,00.");
            return null;
        }
        return preco;
    }

    private static Produto acharIgual(List<Produto> lista, String nome, String variante, UUID ignorar) {
        return lista.stream()
                .filter(p -> !p.getId().equals(ignorar) && p.mesmoQue(nome, variante))
                .findFirst().orElse(null);
    }

    private Produto buscar(UUID lojaId, UUID id) {
        return produtos.findByIdAndLojaId(id, lojaId).orElseThrow(ErroApi::naoEncontrado);
    }
}
