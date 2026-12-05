
package br.edu.ufabc;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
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

public class ControleDisciplinas {

    private static final String PAI = "/matriculas/disciplinas";
    private static final String ALUNOS = "/matriculas/alunos";
    private static final String LOCKS = "/matriculas/locks";

    private ZooKeeper zk;

    private static class Candidato {
        String ra;
        double cr;
        long ordem;

        Candidato(String ra, double cr, long ordem) {
            this.ra = ra;
            this.cr = cr;
            this.ordem = ordem;
        }
    }

    public ControleDisciplinas() throws Exception {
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
        criarNo(PAI);
        criarNo(ALUNOS);
        criarNo(LOCKS);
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

    public void inicializar() throws Exception {
        List<CatalogoDisciplinas.Disciplina> disciplinas =
            CatalogoDisciplinas.carregar();

        for (CatalogoDisciplinas.Disciplina disciplina : disciplinas) {
            String codigo = disciplina.getCodigo();
            String caminho = PAI + "/" + codigo;

            criarNo(caminho + "/alunos");
            criarNo(caminho + "/candidatos");
            criarNo(LOCKS + "/" + codigo);

            String capacidade = String.valueOf(disciplina.getVagas());

            if (zk.exists(caminho, false) == null) {
                zk.create(caminho,
                    capacidade.getBytes(StandardCharsets.UTF_8),
                    ZooDefs.Ids.OPEN_ACL_UNSAFE,
                    CreateMode.PERSISTENT);
            }

            String atual = new String(
                zk.getData(caminho, false, null),
                StandardCharsets.UTF_8);

            if (!atual.equals(capacidade)) {
                throw new Exception(
                    "Capacidade diferente para " + codigo);
            }
        }
    }

    private String obterLock(String codigo) throws Exception {
        String pasta = LOCKS + "/" + codigo;

        String meuLock = zk.create(
            pasta + "/lock-",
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
        }
    }

    private List<Candidato> carregarCandidatos(String codigo)
            throws Exception {

        String pasta = PAI + "/" + codigo + "/candidatos";

        List<String> nos = zk.getChildren(pasta, false);
        List<Candidato> candidatos = new ArrayList<>();

        for (String no : nos) {
            String caminho = pasta + "/" + no;

            String dados = new String(
                zk.getData(caminho, false, null),
                StandardCharsets.UTF_8);

            String[] partes = dados.split(";");

            if (partes.length >= 2) {
                long ordem;

                if (partes.length >= 3) {
                    ordem = Long.parseLong(partes[2]);
                } else {
                    ordem = Long.parseLong(
                        no.substring(no.lastIndexOf('-') + 1));
                }

                candidatos.add(new Candidato(
                    partes[0],
                    Double.parseDouble(partes[1]),
                    ordem
                ));
            }
        }

        candidatos.sort(
            Comparator.comparingDouble((Candidato c) -> c.cr)
                .reversed()
                .thenComparingLong(c -> c.ordem)
        );

        return candidatos;
    }

    private int obterCapacidade(String codigo) throws Exception {
        String caminho = PAI + "/" + codigo;

        return Integer.parseInt(new String(
            zk.getData(caminho, false, null),
            StandardCharsets.UTF_8));
    }

    private String situacao(String codigo, String ra,
            List<Candidato> candidatos, int capacidade) {

        for (int i = 0; i < candidatos.size(); i++) {
            Candidato candidato = candidatos.get(i);

            if (candidato.ra.equals(ra)) {
                int posicao = i + 1;

                if (posicao <= capacidade) {
                    return "Aluno " + ra + " matriculado em " + codigo +
                        " (posição " + posicao + ")";
                }

                return "Aluno " + ra + " na lista de espera de " +
                    codigo + " (posição " + posicao + ")";
            }
        }

        return "Aluno não encontrado em " + codigo;
    }

    public String matricular(String ra, String codigo) throws Exception {
        return matricular(ra, codigo, System.currentTimeMillis());
    }

    public String matricular(String ra, String codigo, long ordem)
            throws Exception {

        if (!ra.matches("[A-Za-z0-9_-]+") ||
            !codigo.matches("[A-Za-z0-9_-]+")) {
            throw new Exception("RA ou código inválido.");
        }

        String caminhoAluno = ALUNOS + "/" + ra;

        if (zk.exists(caminhoAluno, false) == null) {
            throw new Exception("Aluno não cadastrado: " + ra);
        }

        String disciplina = PAI + "/" + codigo;
        String candidatos = disciplina + "/candidatos";

        if (zk.exists(disciplina, false) == null) {
            throw new Exception("Disciplina não encontrada: " + codigo);
        }

        double cr = Double.parseDouble(new String(
            zk.getData(caminhoAluno, false, null),
            StandardCharsets.UTF_8));

        String meuLock = obterLock(codigo);

        try {
            List<Candidato> atuais = carregarCandidatos(codigo);

            for (Candidato candidato : atuais) {
                if (candidato.ra.equals(ra)) {
                    return situacao(codigo, ra, atuais,
                        obterCapacidade(codigo));
                }
            }

            System.out.println(
                "Registrando aluno " + ra + " com CR " + cr +
                " em " + codigo);

            System.out.println(
                "Aguardando 15 segundos com o Lock adquirido...");

            Thread.sleep(15000);

            zk.create(
                candidatos + "/candidato-",
                (ra + ";" + cr + ";" + ordem)
                    .getBytes(StandardCharsets.UTF_8),
                ZooDefs.Ids.OPEN_ACL_UNSAFE,
                CreateMode.PERSISTENT_SEQUENTIAL);

            List<Candidato> atualizados = carregarCandidatos(codigo);

            return situacao(codigo, ra, atualizados,
                obterCapacidade(codigo));

        } finally {
            liberarLock(meuLock);
        }
    }

    public String cancelar(String ra, String codigo) throws Exception {
        if (!ra.matches("[A-Za-z0-9_-]+") ||
            !codigo.matches("[A-Za-z0-9_-]+")) {
            throw new Exception("RA ou código inválido.");
        }

        String disciplina = PAI + "/" + codigo;

        if (zk.exists(disciplina, false) == null) {
            throw new Exception("Disciplina não encontrada: " + codigo);
        }

        String meuLock = obterLock(codigo);

        try {
            String status = "/matriculas/controle/status";
            Stat versao = new Stat();

            String estado = new String(
                zk.getData(status, false, versao),
                StandardCharsets.UTF_8
            );

            if (!estado.equals("ABERTO")) {
                throw new Exception(
                    "Cancelamentos permitidos somente com matrículas abertas."
                );
            }

            String pasta = disciplina + "/candidatos";

            for (String no : zk.getChildren(pasta, false)) {
                String caminho = pasta + "/" + no;

                String dados = new String(
                    zk.getData(caminho, false, null),
                    StandardCharsets.UTF_8
                );

                if (dados.split(";")[0].equals(ra)) {
                    try {
                        zk.multi(java.util.Arrays.asList(
                            Op.check(status, versao.getVersion()),
                            Op.delete(caminho, -1)
                        ));
                    } catch (KeeperException.BadVersionException e) {
                        throw new Exception(
                            "O período foi encerrado. Cancelamento não realizado."
                        );
                    }

                    return "Inscrição do aluno " + ra +
                        " cancelada em " + codigo +
                        ". A classificação foi atualizada.";
                }
            }

            return "O aluno " + ra +
                " não possui inscrição em " + codigo + ".";

        } finally {
            liberarLock(meuLock);
        }
    }

    public String consultarResultado(String ra) throws Exception {
        StringBuilder resultado = new StringBuilder();
        boolean encontrou = false;

        for (CatalogoDisciplinas.Disciplina disciplina :
                CatalogoDisciplinas.carregar()) {

            List<Candidato> candidatos =
                carregarCandidatos(disciplina.getCodigo());

            for (Candidato candidato : candidatos) {
                if (candidato.ra.equals(ra)) {
                    resultado.append(
                        situacao(
                            disciplina.getCodigo(),
                            ra,
                            candidatos,
                            obterCapacidade(disciplina.getCodigo())
                        )
                    ).append("\n");

                    encontrou = true;
                }
            }
        }

        if (!encontrou) {
            return "Nenhuma solicitação encontrada para o aluno " + ra;
        }

        return resultado.toString();
    }

    public void listar() throws Exception {
        for (CatalogoDisciplinas.Disciplina disciplina :
                CatalogoDisciplinas.carregar()) {

            String codigo = disciplina.getCodigo();

            List<Candidato> candidatos = carregarCandidatos(codigo);
            int capacidade = obterCapacidade(codigo);

            int matriculados = Math.min(candidatos.size(), capacidade);
            int espera = Math.max(0, candidatos.size() - capacidade);

            System.out.println(
                codigo + " - " + disciplina.getNome() +
                ": " + matriculados + "/" + capacidade +
                " matriculados; " + espera + " em lista de espera");

            for (int i = 0; i < candidatos.size(); i++) {
                Candidato c = candidatos.get(i);

                System.out.println(
                    "  " + (i + 1) + "º - RA " + c.ra +
                    " - CR " + c.cr +
                    (i < capacidade ? " - Matriculado" : " - Espera")
                );
            }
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

            if (args.length == 1 && args[0].equals("listar")) {
                controle.listar();

            } else if (args.length == 2 && args[0].equals("consultar")) {
                System.out.println(
                    controle.consultarResultado(args[1]));

            } else if (args.length == 3 && args[0].equals("cancelar")) {
                System.out.println(
                    controle.cancelar(args[1], args[2]));

            } else if (args.length == 2) {
                System.out.println(
                    controle.matricular(args[0], args[1]));

            } else if (args.length != 0) {
                System.out.println(
                    "Comandos: listar | consultar <RA> | cancelar <RA> <CODIGO>"
                );
            }

        } finally {
            controle.fechar();
        }
    }
}
