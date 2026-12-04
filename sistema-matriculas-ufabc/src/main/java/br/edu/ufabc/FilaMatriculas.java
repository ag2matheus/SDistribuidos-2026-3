
package br.edu.ufabc;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.apache.zookeeper.CreateMode;
import org.apache.zookeeper.KeeperException;
import org.apache.zookeeper.Watcher;
import org.apache.zookeeper.ZooDefs;
import org.apache.zookeeper.ZooKeeper;

public class FilaMatriculas {

    private static final String SERVIDOR = "127.0.0.1:2181";
    private static final String PAI = "/matriculas";
    private static final String FILA = PAI + "/fila";

    private ZooKeeper zk;

    public FilaMatriculas() throws Exception {
        CountDownLatch conexao = new CountDownLatch(1);

        zk = new ZooKeeper(SERVIDOR, 3000, evento -> {
            if (evento.getState() ==
                Watcher.Event.KeeperState.SyncConnected) {
                conexao.countDown();
            }
        });

        conexao.await();

        criarNo(PAI);
        criarNo(FILA);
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

    public void produzir(String solicitacao) throws Exception {
        zk.create(FILA + "/pedido-",
            solicitacao.getBytes(StandardCharsets.UTF_8),
            ZooDefs.Ids.OPEN_ACL_UNSAFE,
            CreateMode.PERSISTENT_SEQUENTIAL);

        System.out.println("Solicitação enviada: " + solicitacao);
    }

    public String consumir() throws Exception {
        return consumir(null);
    }

    public String consumir(EstadoMatriculas controle) throws Exception {
        while (true) {
            CountDownLatch espera = new CountDownLatch(1);

            List<String> itens = zk.getChildren(FILA, evento -> {
                if (evento.getType() ==
                    Watcher.Event.EventType.NodeChildrenChanged) {
                    espera.countDown();
                }
            });

            Collections.sort(itens);

            if (itens.isEmpty()) {
                if (controle != null &&
                    controle.consultar().equals("ENCERRANDO")) {
                    return null;
                }

                espera.await(1, TimeUnit.SECONDS);
                continue;
            }

            String caminho = FILA + "/" + itens.get(0);

            try {
                byte[] dados = zk.getData(caminho, false, null);
                zk.delete(caminho, -1);

                return new String(dados, StandardCharsets.UTF_8);

            } catch (KeeperException.NoNodeException e) {
                // Outro worker retirou o pedido.
            }
        }
    }

    public void fechar() throws Exception {
        zk.close();
    }

    public static void main(String[] args) throws Exception {
        FilaMatriculas fila = new FilaMatriculas();

        try {
            if (args[0].equals("p")) {
                fila.produzir(args[1]);

            } else if (args[0].equals("c")) {
                System.out.println("Worker recebeu: " + fila.consumir());
            }
        } finally {
            fila.fechar();
        }
    }
}
