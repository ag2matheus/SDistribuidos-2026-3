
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

public class ControleDisciplinas {

    private static final String PAI = "/matriculas/disciplinas";
    private static final String LOCKS = "/matriculas/locks";

    private ZooKeeper zk;

    public ControleDisciplinas() throws Exception {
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
        criarNo(PAI);
        criarNo(LOCKS);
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

    public void inicializar() throws Exception {
        List<CatalogoDisciplinas.Disciplina> disciplinas =
                CatalogoDisciplinas.carregar();

        for (CatalogoDisciplinas.Disciplina disciplina : disciplinas) {
            String codigo = disciplina.getCodigo();
            String caminho = PAI + "/" + codigo;
            String alunos = caminho + "/alunos";

            byte[] capacidade = String.valueOf(disciplina.getVagas())
                    .getBytes(StandardCharsets.UTF_8);

            if (zk.exists(caminho, false) == null) {
                try {
                    zk.create(caminho, capacidade,
                        ZooDefs.Ids.OPEN_ACL_UNSAFE,
                        CreateMode.PERSISTENT);
                } catch (KeeperException.NodeExistsException e) {
                    // Outro processo inicializou a disciplina.
                }
            }

            String capacidadeAtual = new String(
                    zk.getData(caminho, false, null),
                    StandardCharsets.UTF_8);

            if (!capacidadeAtual.equals(String.valueOf(disciplina.getVagas()))) {
                throw new Exception(
                    "Capacidade diferente para a disciplina " + codigo);
            }

            criarNo(alunos);
            criarNo(LOCKS + "/" + codigo);
        }
    }

    private String obterLock(String codigo) throws Exception {
        String pasta = LOCKS + "/" + codigo;

        String meuLock = zk.create(pasta + "/lock-",
            new byte[0],
            ZooDefs.Ids.OPEN_ACL_UNSAFE,
            CreateMode.EPHEMERAL_SEQUENTIAL);

        while (true) {
            List<String> locks = zk.getChildren(pasta, false);
            Collections.sort(locks);

            String nome = meuLock.substring(pasta.length() + 1);
            int posicao = locks.indexOf(nome);

            if (posicao == 0) {
                return meuLock;
            }

            String anterior = pasta + "/" + locks.get(posicao - 1);
            CountDownLatch espera = new CountDownLatch(1);

            if (zk.exists(anterior, evento -> {
                if (evento.getType() ==
                    Watcher.Event.EventType.NodeDeleted) {
                    espera.countDown();
                }
            }) != null) {
                espera.await();
            }
        }
    }

    private void liberarLock(String meuLock) throws Exception {
        try {
            if (zk.exists(meuLock, false) != null) {
                zk.delete(meuLock, -1);
            }
        } catch (KeeperException.NoNodeException e) {
            // O Lock já foi removido.
        }
    }

    public String matricular(String ra, String codigo) throws Exception {
        if (!ra.matches("[A-Za-z0-9_-]+")) {
            throw new Exception("RA inválido.");
        }

        String disciplina = PAI + "/" + codigo;
        String alunos = disciplina + "/alunos";

        if (zk.exists(disciplina, false) == null) {
            throw new Exception("Disciplina não encontrada: " + codigo);
        }

        String meuLock = obterLock(codigo);

        try {
            String caminhoAluno = alunos + "/" + ra;

            if (zk.exists(caminhoAluno, false) != null) {
                return "Aluno já matriculado em " + codigo;
            }

            int capacidade = Integer.parseInt(
                new String(zk.getData(disciplina, false, null),
                    StandardCharsets.UTF_8));

            int ocupadas = zk.getChildren(alunos, false).size();

            if (ocupadas >= capacidade) {
                return "Sem vagas em " + codigo;
            }

            System.out.println("Vaga disponível para " + ra + ".");
            System.out.println("Aguardando 15 segundos com o Lock adquirido...");

            Thread.sleep(15000);

            zk.create(caminhoAluno,
                ra.getBytes(StandardCharsets.UTF_8),
                ZooDefs.Ids.OPEN_ACL_UNSAFE,
                CreateMode.PERSISTENT);

            return "Matrícula aprovada em " + codigo;

        } finally {
            liberarLock(meuLock);
        }
    }

    public void listar() throws Exception {
        List<CatalogoDisciplinas.Disciplina> disciplinas =
                CatalogoDisciplinas.carregar();

        for (CatalogoDisciplinas.Disciplina disciplina : disciplinas) {
            String caminho = PAI + "/" +
                    disciplina.getCodigo() + "/alunos";

            int ocupadas = zk.getChildren(caminho, false).size();

            int capacidade = Integer.parseInt(
                new String(zk.getData(
                    PAI + "/" + disciplina.getCodigo(),
                    false, null), StandardCharsets.UTF_8));

            System.out.println(
                disciplina.getCodigo() + " - " +
                disciplina.getNome() + ": " +
                ocupadas + "/" + capacidade + " vagas ocupadas"
            );
        }
    }

    public void fechar() throws Exception {
        if (zk != null) {
            zk.close();
        }
    }

    public static void main(String[] args) throws Exception {
        ControleDisciplinas controle = new ControleDisciplinas();

        try {
            controle.inicializar();

            if (args.length == 2) {
                System.out.println(controle.matricular(args[0], args[1]));
            } else if (args.length != 0) {
                System.out.println("Uso: ControleDisciplinas <RA> <CODIGO>");
            }

            controle.listar();

        } finally {
            controle.fechar();
        }
    }
}
