
package br.edu.ufabc;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;

import org.apache.zookeeper.CreateMode;
import org.apache.zookeeper.KeeperException;
import org.apache.zookeeper.ZooDefs;
import org.apache.zookeeper.ZooKeeper;
import org.apache.zookeeper.Watcher;

public class EstadoMatriculas {

    private static final String CONTROLE = "/matriculas/controle";
    private static final String STATUS = CONTROLE + "/status";

    private ZooKeeper zk;

    public EstadoMatriculas() throws Exception {
        CountDownLatch conexao = new CountDownLatch(1);

        String servidor = ConfiguracaoZooKeeper.obterServidor();

        zk = new ZooKeeper(servidor, 3000, evento -> {
            if (evento.getState() ==
                Watcher.Event.KeeperState.SyncConnected) {
                conexao.countDown();
            }
        });

        conexao.await();

        criarNo("/matriculas");
        criarNo(CONTROLE);

        if (zk.exists(STATUS, false) == null) {
            try {
                zk.create(STATUS,
                    "AGUARDANDO".getBytes(StandardCharsets.UTF_8),
                    ZooDefs.Ids.OPEN_ACL_UNSAFE,
                    CreateMode.PERSISTENT);
            } catch (KeeperException.NodeExistsException e) {
                // O estado já foi criado por outro processo.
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
                // O nó já existe.
            }
        }
    }

    public String consultar() throws Exception {
        byte[] dados = zk.getData(STATUS, false, null);
        return new String(dados, StandardCharsets.UTF_8);
    }

    public void alterar(String novoEstado) throws Exception {
        zk.setData(STATUS,
            novoEstado.getBytes(StandardCharsets.UTF_8), -1);

        System.out.println("Período de matrícula: " + novoEstado);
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
        zk.close();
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
                    System.out.println("Não é possível iniciar. Estado: " + estado);
                }

            } else if (args[0].equals("encerrar")) {
                if (estado.equals("ABERTO")) {
                    controle.alterar("ENCERRANDO");
                } else {
                    System.out.println("Não é possível encerrar. Estado: " + estado);
                }
            }
        } finally {
            controle.fechar();
        }
    }
}
