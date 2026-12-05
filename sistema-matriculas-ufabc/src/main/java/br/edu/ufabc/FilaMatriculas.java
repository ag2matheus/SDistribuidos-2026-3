
package br.edu.ufabc;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.apache.zookeeper.CreateMode;
import org.apache.zookeeper.KeeperException;
import org.apache.zookeeper.Op;
import org.apache.zookeeper.Watcher;
import org.apache.zookeeper.ZooDefs;
import org.apache.zookeeper.ZooKeeper;
import org.apache.zookeeper.data.Stat;

public class FilaMatriculas {

    private static final String PAI = "/matriculas";
    private static final String FILA = PAI + "/fila";
    private static final String PROCESSANDO = PAI + "/processando";
    private static final String STATUS = PAI + "/controle/status";

    private ZooKeeper zk;
    private String nomeWorker;
    private String pedidoAtual;
    private String reservaAtual;
    private long ordemAtual;

    public FilaMatriculas() throws Exception {
        this("Worker");
    }

    public FilaMatriculas(String nomeWorker) throws Exception {
        this.nomeWorker = nomeWorker;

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

        criarNo(PAI);
        criarNo(FILA);
        criarNo(PROCESSANDO);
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

    public void produzir(String solicitacao) throws Exception {

        Stat versao = new Stat();

        byte[] dados = zk.getData(STATUS, false, versao);

        String estado = new String(dados, StandardCharsets.UTF_8);

        if (!estado.equals("ABERTO")) {
            throw new Exception("Matrículas não estão abertas.");
        }

        try {
            zk.multi(Arrays.asList(
                Op.check(STATUS, versao.getVersion()),
                Op.create(
                    FILA + "/pedido-",
                    solicitacao.getBytes(StandardCharsets.UTF_8),
                    ZooDefs.Ids.OPEN_ACL_UNSAFE,
                    CreateMode.PERSISTENT_SEQUENTIAL
                )
            ));

            System.out.println("Solicitação enviada: " + solicitacao);

        } catch (KeeperException.BadVersionException e) {
            throw new Exception(
                "O período foi encerrado. Solicitação não enviada."
            );
        }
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

            for (String item : itens) {
                String caminho = FILA + "/" + item;
                String reserva = PROCESSANDO + "/" + item;

                try {
                    zk.create(
                        reserva,
                        nomeWorker.getBytes(StandardCharsets.UTF_8),
                        ZooDefs.Ids.OPEN_ACL_UNSAFE,
                        CreateMode.EPHEMERAL
                    );

                    byte[] dados = zk.getData(caminho, false, null);

                    pedidoAtual = caminho;
                    reservaAtual = reserva;

                    String numero =
                        item.substring(item.lastIndexOf('-') + 1);

                    ordemAtual = Long.parseLong(numero);

                    return new String(dados, StandardCharsets.UTF_8);

                } catch (KeeperException.NodeExistsException e) {
                } catch (KeeperException.NoNodeException e) {
                    try {
                        zk.delete(reserva, -1);
                    } catch (KeeperException.NoNodeException ignorado) {
                    }
                }
            }

            if (controle != null &&
                controle.consultar().equals("ENCERRANDO")) {
                return null;
            }

            espera.await(1, TimeUnit.SECONDS);
        }
    }

    public long obterOrdemAtual() {
        return ordemAtual;
    }

    public void confirmar() throws Exception {
        if (pedidoAtual == null) {
            return;
        }

        try {
            zk.delete(pedidoAtual, -1);

            System.out.println("Pedido confirmado e removido da fila.");

            zk.delete(reservaAtual, -1);

        } finally {
            pedidoAtual = null;
            reservaAtual = null;
            ordemAtual = 0;
        }
    }

    public void fechar() throws Exception {
        if (zk != null) {
            zk.close();
        }
    }

    public static void main(String[] args) throws Exception {
        FilaMatriculas fila = new FilaMatriculas();

        try {
            if (args.length >= 2 && args[0].equals("p")) {
                fila.produzir(args[1]);

            } else if (args.length >= 1 && args[0].equals("c")) {
                String pedido = fila.consumir();

                if (pedido != null) {
                    System.out.println("Pedido recebido: " + pedido);
                }
            }
        } finally {
            fila.fechar();
        }
    }
}
