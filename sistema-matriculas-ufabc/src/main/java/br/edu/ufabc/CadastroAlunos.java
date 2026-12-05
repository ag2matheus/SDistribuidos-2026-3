
package br.edu.ufabc;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.apache.zookeeper.CreateMode;
import org.apache.zookeeper.KeeperException;
import org.apache.zookeeper.Watcher;
import org.apache.zookeeper.ZooDefs;
import org.apache.zookeeper.ZooKeeper;

public class CadastroAlunos {

    private static final String CAMINHO = "/matriculas/alunos";

    private ZooKeeper zk;

    public static class Aluno {
        private String ra;
        private double cr;

        public Aluno(String ra, double cr) {
            this.ra = ra;
            this.cr = cr;
        }

        public String getRa() {
            return ra;
        }

        public double getCr() {
            return cr;
        }
    }

    public CadastroAlunos() throws Exception {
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

    public List<Aluno> carregar() throws Exception {
        List<Aluno> alunos = new ArrayList<>();
        Set<String> ras = new HashSet<>();

        InputStream arquivo = CadastroAlunos.class
            .getResourceAsStream("/alunosMatriculados.txt");

        if (arquivo == null) {
            throw new Exception("Arquivo alunosMatriculados.txt não encontrado.");
        }

        try (BufferedReader leitor = new BufferedReader(
                new InputStreamReader(arquivo, StandardCharsets.UTF_8))) {

            String linha;

            while ((linha = leitor.readLine()) != null) {
                if (linha.isBlank()) {
                    continue;
                }

                String[] dados = linha.split(";");

                if (dados.length != 2) {
                    throw new Exception("Linha inválida: " + linha);
                }

                String ra = dados[0].trim();
                double cr = Double.parseDouble(dados[1].trim());

                if (!ra.matches("[A-Za-z0-9_-]+")) {
                    throw new Exception("RA inválido: " + ra);
                }

                if (!Double.isFinite(cr) || cr < 0 || cr > 4 ||
                    Math.abs(cr * 10 - Math.round(cr * 10)) > 0.000001) {
                    throw new Exception("CR inválido para o aluno " + ra);
                }

                if (!ras.add(ra)) {
                    throw new Exception("RA duplicado: " + ra);
                }

                alunos.add(new Aluno(ra, cr));
            }
        }

        return alunos;
    }

    public void inicializar() throws Exception {
        for (Aluno aluno : carregar()) {
            String caminho = CAMINHO + "/" + aluno.getRa();
            String cr = Double.toString(aluno.getCr());

            if (zk.exists(caminho, false) != null) {
                String existente = new String(
                    zk.getData(caminho, false, null),
                    StandardCharsets.UTF_8
                );

                if (Double.parseDouble(existente) != aluno.getCr()) {
                    throw new Exception(
                        "CR diferente do cadastro existente para o RA " +
                        aluno.getRa()
                    );
                }

                System.out.println(
                    "Aluno " + aluno.getRa() + " já cadastrado."
                );

            } else {
                try {
                    zk.create(
                        caminho,
                        cr.getBytes(StandardCharsets.UTF_8),
                        ZooDefs.Ids.OPEN_ACL_UNSAFE,
                        CreateMode.PERSISTENT
                    );

                    System.out.println(
                        "Aluno " + aluno.getRa() +
                        " cadastrado com CR " + cr
                    );

                } catch (KeeperException.NodeExistsException e) {
                    throw new Exception(
                        "Conflito ao cadastrar o aluno " + aluno.getRa()
                    );
                }
            }
        }
    }

    public void fechar() throws Exception {
        if (zk != null) {
            zk.close();
        }
    }

    public static void main(String[] args) throws Exception {
        CadastroAlunos cadastro = new CadastroAlunos();

        try {
            cadastro.inicializar();
            System.out.println("Cadastro de alunos concluído.");
        } finally {
            cadastro.fechar();
        }
    }
}
