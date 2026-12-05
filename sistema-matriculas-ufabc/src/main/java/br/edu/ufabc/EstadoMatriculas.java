
package br.edu.ufabc;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.apache.zookeeper.CreateMode;
import org.apache.zookeeper.KeeperException;
import org.apache.zookeeper.Watcher;
import org.apache.zookeeper.ZooDefs;
import org.apache.zookeeper.ZooKeeper;

public class EstadoMatriculas {

    private static final String CONTROLE = "/matriculas/controle";
    private static final String STATUS = CONTROLE + "/status";

    private ZooKeeper zk;

    public EstadoMatriculas() throws Exception {
        CountDownLatch conexao = new CountDownLatch(1);

        zk = new ZooKeeper(
            ConfiguracaoZooKeeper.obterServidor(),
            3000,
            evento -> {
                if (evento.getState() ==
                    Watcher.Event.KeeperState.SyncConnected) {
                    conexao.countDown();
                }
            }
        );

        if (!conexao.await(5, TimeUnit.SECONDS)) {
            throw new Exception("Não foi possível conectar ao ZooKeeper.");
        }

        criarNo("/matriculas");
        criarNo(CONTROLE);

        if (zk.exists(STATUS, false) == null) {
            try {
                zk.create(STATUS,
                    "AGUARDANDO".getBytes(StandardCharsets.UTF_8),
                    ZooDefs.Ids.OPEN_ACL_UNSAFE,
                    CreateMode.PERSISTENT);
            } catch (KeeperException.NodeExistsException e) {
            }
        }
    }

    private void criarNo(String caminho) throws Exception {
        if (zk.exists(caminho, false) == null) {
            try {
                zk.create(caminho, new byte[0],
                    ZooDefs.Ids.OPEN_ACL_UNSAFE,
                    CreateMode.PERSISTENT);
            } catch (KeeperException.NodeExistsException e) {
            }
        }
    }

    public String consultar() throws Exception {
        return new String(
            zk.getData(STATUS, false, null),
            StandardCharsets.UTF_8
        );
    }

    public void alterar(String novoEstado) throws Exception {
        zk.setData(STATUS,
            novoEstado.getBytes(StandardCharsets.UTF_8), -1);

        System.out.println("Período de matrícula: " + novoEstado);
    }

    private void verificarVazio(String caminho) throws Exception {
        if (zk.exists(caminho, false) == null) {
            return;
        }

        List<String> filhos = zk.getChildren(caminho, false);

        if (!filhos.isEmpty()) {
            throw new Exception(
                "Não é possível reiniciar. Existem processos ativos em: "
                + caminho
            );
        }
    }

    private void limparFilhos(String caminho) throws Exception {
        if (zk.exists(caminho, false) == null) {
            return;
        }

        List<String> filhos = zk.getChildren(caminho, false);

        for (String filho : filhos) {
            zk.delete(caminho + "/" + filho, -1);
        }
    }

    public void reiniciar() throws Exception {
        String estado = consultar();

        if (!estado.equals("AGUARDANDO") &&
            !estado.equals("ENCERRANDO")) {
            throw new Exception(
                "Não é possível reiniciar com matrículas abertas."
            );
        }

        // Verifica se todos os workers já foram encerrados.
        verificarVazio("/matriculas/eleicao");
        verificarVazio("/matriculas/barreira-encerramento");
        verificarVazio("/matriculas/processando");

        // Verifica se existem Locks ocupados.
        for (CatalogoDisciplinas.Disciplina disciplina :
                CatalogoDisciplinas.carregar()) {
            verificarVazio(
                "/matriculas/locks/" + disciplina.getCodigo()
            );
        }

        // Remove solicitações antigas.
        limparFilhos("/matriculas/fila");

        // Remove candidatos das disciplinas.
        for (CatalogoDisciplinas.Disciplina disciplina :
                CatalogoDisciplinas.carregar()) {
            limparFilhos(
                "/matriculas/disciplinas/" +
                disciplina.getCodigo() + "/candidatos"
            );
        }

        alterar("AGUARDANDO");

        System.out.println("Sistema preparado para nova simulação.");
    }

    public void aguardarAbertura() throws Exception {
        while (true) {
            CountDownLatch espera = new CountDownLatch(1);

            byte[] dados = zk.getData(STATUS, evento -> {
                if (evento.getType() ==
                    Watcher.Event.EventType.NodeDataChanged) {
                    espera.countDown();
                }
            }, null);

            String estado = new String(dados, StandardCharsets.UTF_8);

            if (estado.equals("ABERTO")) {
                System.out.println("Período aberto! Worker iniciado.");
                return;
            }

            System.out.println("Aguardando abertura das matrículas...");
            espera.await();
        }
    }

    public void fechar() throws Exception {
        if (zk != null) {
            zk.close();
        }
    }

    public static void main(String[] args) throws Exception {
        EstadoMatriculas controle = new EstadoMatriculas();

        try {
            String estado = controle.consultar();

            if (args.length == 0 || args[0].equals("status")) {
                System.out.println("Estado atual: " + estado);

            } else if (args[0].equals("iniciar")) {
                if (estado.equals("AGUARDANDO")) {
                    controle.alterar("ABERTO");
                } else {
                    System.out.println(
                        "Não é possível iniciar. Estado: " + estado
                    );
                }

            } else if (args[0].equals("encerrar")) {
                if (estado.equals("ABERTO")) {
                    controle.alterar("ENCERRANDO");
                } else {
                    System.out.println(
                        "Não é possível encerrar. Estado: " + estado
                    );
                }

            } else if (args[0].equals("reiniciar")) {
                controle.reiniciar();

            } else {
                System.out.println(
                    "Comandos: status, iniciar, encerrar, reiniciar"
                );
            }

        } finally {
            controle.fechar();
        }
    }
}
