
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

public class EleicaoLider {

    private static final String ELEICAO = "/matriculas/eleicao";
    private static final String PREFIXO = "worker-";

    private ZooKeeper zk;
    private volatile String meuCaminho;
    private String nome;
    private volatile boolean lider = false;

    public EleicaoLider(String nome) throws Exception {
        this.nome = nome;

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

    public void iniciarEleicao() throws Exception {
        if (meuCaminho == null) {
            meuCaminho = zk.create(
                ELEICAO + "/" + PREFIXO,
                nome.getBytes(),
                ZooDefs.Ids.OPEN_ACL_UNSAFE,
                CreateMode.EPHEMERAL_SEQUENTIAL
            );

            System.out.println(nome + " entrou na eleição.");
        }
    }

    public void aguardarEleicao(int totalWorkers) throws Exception {
        iniciarEleicao();

        while (true) {
            CountDownLatch espera = new CountDownLatch(1);

            List<String> workers = zk.getChildren(ELEICAO, evento -> {
                espera.countDown();
            });

            workers.removeIf(item -> !item.startsWith(PREFIXO));
            Collections.sort(workers);

            if (workers.size() >= totalWorkers) {
                String meuNo = obterIdentificador();

                lider = workers.get(0).equals(meuNo);

                if (lider) {
                    System.out.println();
                    System.out.println("========================================");
                    System.out.println("       " + nome + " FOI ELEITO LIDER!");
                    System.out.println("========================================");
                    System.out.println();
                }

                return;
            }

            espera.await(1, TimeUnit.SECONDS);
        }
    }

    public void participar() throws Exception {
        iniciarEleicao();

        while (true) {
            List<String> workers = zk.getChildren(ELEICAO, false);

            workers.removeIf(item -> !item.startsWith(PREFIXO));
            Collections.sort(workers);

            String meuNo = obterIdentificador();
            int posicao = workers.indexOf(meuNo);

            if (posicao < 0) {
                throw new Exception(
                    "Registro do worker removido da eleição."
                );
            }

            if (posicao == 0) {
                if (!lider) {
                    System.out.println();
                    System.out.println("========================================");
                    System.out.println("     " + nome + " ASSUMIU A LIDERANCA!");
                    System.out.println("========================================");
                    System.out.println();
                }

                lider = true;
                return;
            }

            String anterior = workers.get(posicao - 1);
            String caminhoAnterior = ELEICAO + "/" + anterior;

            CountDownLatch espera = new CountDownLatch(1);

            if (zk.exists(caminhoAnterior, evento -> {
                if (evento.getType() ==
                    Watcher.Event.EventType.NodeDeleted) {
                    espera.countDown();
                }
            }) != null) {
                espera.await();
            }
        }
    }

    public String obterIdentificador() {
        if (meuCaminho == null) {
            throw new IllegalStateException(
                "Worker ainda não entrou na eleição."
            );
        }

        return meuCaminho.substring(ELEICAO.length() + 1);
    }

    public boolean souLiderAtual() throws Exception {
        List<String> workers = zk.getChildren(ELEICAO, false);

        workers.removeIf(item -> !item.startsWith(PREFIXO));
        Collections.sort(workers);

        lider = !workers.isEmpty() &&
            workers.get(0).equals(obterIdentificador());

        return lider;
    }

    public boolean isLider() {
        return lider;
    }

    public void fechar() throws Exception {
        if (zk != null) {
            zk.close();
        }
    }
}
