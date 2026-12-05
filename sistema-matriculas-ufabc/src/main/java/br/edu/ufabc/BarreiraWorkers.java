
package br.edu.ufabc;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.apache.zookeeper.CreateMode;
import org.apache.zookeeper.KeeperException;
import org.apache.zookeeper.Watcher;
import org.apache.zookeeper.ZooDefs;
import org.apache.zookeeper.ZooKeeper;

public class BarreiraWorkers {

    private static final String CAMINHO = "/matriculas/barreira-encerramento";

    private ZooKeeper zk;
    private String meuNo;
    private int totalWorkers;

    public BarreiraWorkers(int totalWorkers) throws Exception {
        this.totalWorkers = totalWorkers;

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
        criarNo(CAMINHO);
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

    public void aguardar() throws Exception {

        meuNo = zk.create(
            CAMINHO + "/worker-",
            new byte[0],
            ZooDefs.Ids.OPEN_ACL_UNSAFE,
            CreateMode.EPHEMERAL_SEQUENTIAL
        );

        System.out.println("Worker chegou à barreira.");

        while (true) {
            CountDownLatch espera = new CountDownLatch(1);

            List<String> workers = zk.getChildren(
                CAMINHO,
                evento -> espera.countDown()
            );

            if (workers.size() >= totalWorkers) {
                System.out.println("Todos os workers chegaram à barreira.");
                return;
            }

            espera.await();
        }
    }

    public void liberar() throws Exception {

        if (meuNo != null && zk.exists(meuNo, false) != null) {
            zk.delete(meuNo, -1);
            meuNo = null;
        }

        while (true) {
            CountDownLatch espera = new CountDownLatch(1);

            List<String> workers = zk.getChildren(
                CAMINHO,
                evento -> espera.countDown()
            );

            if (workers.isEmpty()) {
                System.out.println("Barreira liberada.");
                return;
            }

            espera.await();
        }
    }

    public void fechar() throws Exception {
        if (zk != null) {
            zk.close();
        }
    }

    public static void main(String[] args) throws Exception {

        String nome = args.length > 0 ? args[0] : "Worker";
        int total = Integer.getInteger("workers.total", 3);

        BarreiraWorkers barreira = new BarreiraWorkers(total);

        try {
            System.out.println(nome + " aguardando os demais workers.");

            barreira.aguardar();

            System.out.println(nome + " passou pela barreira.");

            barreira.liberar();

        } finally {
            barreira.fechar();
        }
    }
}
