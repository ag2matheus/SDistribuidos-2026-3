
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
    private String meuCaminho;
    private String nome;
    private volatile boolean lider = false;

    public EleicaoLider(String nome) throws Exception {
        this.nome = nome;

        CountDownLatch conexao = new CountDownLatch(1);

        String servidor = ConfiguracaoZooKeeper.obterServidor();

        zk = new ZooKeeper(servidor, 3000, evento -> {
            if (evento.getState() ==
                Watcher.Event.KeeperState.SyncConnected) {
                conexao.countDown();
            }
        });

        if (!conexao.await(5, TimeUnit.SECONDS)) {
            throw new Exception("Não foi possível conectar ao ZooKeeper.");
        }

        criarNo("/matriculas");
        criarNo(ELEICAO);
    }

    private void criarNo(String caminho) throws Exception {
        if (zk.exists(caminho, false) == null) {
            try {
                zk.create(caminho, new byte[0],
                    ZooDefs.Ids.OPEN_ACL_UNSAFE,
                    CreateMode.PERSISTENT);
            } catch (KeeperException.NodeExistsException e) {
                // Outro processo criou o nó.
            }
        }
    }

    public void participar() throws Exception {
        meuCaminho = zk.create(ELEICAO + "/" + PREFIXO,
            nome.getBytes(),
            ZooDefs.Ids.OPEN_ACL_UNSAFE,
            CreateMode.EPHEMERAL_SEQUENTIAL);

        System.out.println(nome + " entrou na eleição.");

        while (true) {
            List<String> workers = zk.getChildren(ELEICAO, false);
            workers.removeIf(item -> !item.startsWith(PREFIXO));
            Collections.sort(workers);

            String meuNo = meuCaminho.substring(ELEICAO.length() + 1);
            int posicao = workers.indexOf(meuNo);

            if (posicao == 0) {
                lider = true;
                System.out.println(nome + " foi eleito LÍDER!");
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
                System.out.println(nome + " aguardando o líder anterior.");
                espera.await();
            }
        }
    }

    public boolean isLider() {
        return lider;
    }

    public void fechar() throws Exception {
        if (zk != null) {
            zk.close();
        }
    }

    public static void main(String[] args) throws Exception {
        String nome = args.length > 0 ? args[0] : "Worker";

        EleicaoLider eleicao = new EleicaoLider(nome);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                eleicao.fechar();
            } catch (Exception e) {
                System.out.println("Erro ao fechar conexão.");
            }
        }));

        eleicao.participar();

        // Mantém o processo ativo enquanto ele for o líder.
        new CountDownLatch(1).await();
    }
}
