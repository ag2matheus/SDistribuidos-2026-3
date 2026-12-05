
package br.edu.ufabc;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.apache.zookeeper.CreateMode;
import org.apache.zookeeper.KeeperException;
import org.apache.zookeeper.Watcher;
import org.apache.zookeeper.ZooDefs;
import org.apache.zookeeper.ZooKeeper;

public class BarreiraWorkers {

    private static final String CAMINHO =
        "/matriculas/barreira-encerramento";

    private static final String ELEICAO =
        "/matriculas/eleicao";

    private static final String LIBERADA =
        CAMINHO + "/liberada";

    private ZooKeeper zk;
    private String meuNo;
    private String identificadorWorker;

    public BarreiraWorkers(String identificadorWorker) throws Exception {
        this.identificadorWorker = identificadorWorker;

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
            throw new Exception(
                "Não foi possível conectar ao ZooKeeper."
            );
        }

        criarNo("/matriculas");
        criarNo(CAMINHO);
        criarNo(ELEICAO);
    }

    private void criarNo(String caminho) throws Exception {
        if (zk.exists(caminho, false) == null) {
            try {
                zk.create(
                    caminho,
                    new byte[0],
                    ZooDefs.Ids.OPEN_ACL_UNSAFE,
                    CreateMode.PERSISTENT
                );
            } catch (KeeperException.NodeExistsException e) {
            }
        }
    }

    public void aguardar() throws Exception {

        meuNo = CAMINHO + "/" + identificadorWorker;

        zk.create(
            meuNo,
            identificadorWorker.getBytes(),
            ZooDefs.Ids.OPEN_ACL_UNSAFE,
            CreateMode.EPHEMERAL
        );

        System.out.println(
            identificadorWorker + " chegou à barreira."
        );

        while (true) {

            CountDownLatch espera = new CountDownLatch(1);

            List<String> ativos = zk.getChildren(
                ELEICAO,
                evento -> espera.countDown()
            );

            List<String> chegadas = zk.getChildren(
                CAMINHO,
                evento -> espera.countDown()
            );

            ativos.removeIf(
                worker -> !worker.startsWith("worker-")
            );

            chegadas.removeIf(
                chegada -> chegada.equals("liberada")
            );

            Collections.sort(ativos);

            System.out.println(
                "Barreira: " + chegadas.size() +
                " chegadas / " + ativos.size() +
                " workers ativos."
            );

            if (!ativos.contains(identificadorWorker)) {
                throw new Exception(
                    "Worker não está mais registrado na eleição."
                );
            }

            boolean todosChegaram = !ativos.isEmpty()
                && chegadas.containsAll(ativos);

            if (todosChegaram) {
                System.out.println();
                System.out.println(
                    "========================================"
                );
                System.out.println(
                    " TODOS OS WORKERS ATIVOS CHEGARAM!"
                );
                System.out.println(
                    "========================================"
                );
                System.out.println();

                return;
            }

            espera.await(1, TimeUnit.SECONDS);
        }
    }

    public boolean estaLiberada() throws Exception {

        if (zk.exists(LIBERADA, false) == null) {
            return false;
        }

        if (meuNo != null && zk.exists(meuNo, false) != null) {
            try {
                zk.delete(meuNo, -1);
            } catch (KeeperException.NoNodeException e) {
            }

            meuNo = null;
        }

        return true;
    }

    public void liberar() throws Exception {

        System.out.println(
            identificadorWorker + " liberando a barreira."
        );

        try {
            zk.create(
                LIBERADA,
                identificadorWorker.getBytes(),
                ZooDefs.Ids.OPEN_ACL_UNSAFE,
                CreateMode.EPHEMERAL
            );
        } catch (KeeperException.NodeExistsException e) {
            System.out.println("A barreira já foi liberada.");
        }

        if (meuNo != null && zk.exists(meuNo, false) != null) {
            zk.delete(meuNo, -1);
            meuNo = null;
        }

        while (true) {

            List<String> chegadas = zk.getChildren(CAMINHO, false);

            chegadas.removeIf(
                chegada -> chegada.equals("liberada")
            );

            if (chegadas.isEmpty()) {
                System.out.println("Barreira liberada.");
                return;
            }

            Thread.sleep(300);
        }
    }

    public void fechar() throws Exception {
        if (zk != null) {
            zk.close();
        }
    }
}
