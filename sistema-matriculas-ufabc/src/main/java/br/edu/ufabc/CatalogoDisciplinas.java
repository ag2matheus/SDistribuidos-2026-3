
package br.edu.ufabc;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

public class CatalogoDisciplinas {

    public static class Disciplina {
        private String codigo;
        private String nome;
        private int vagas;

        public Disciplina(String codigo, String nome, int vagas) {
            this.codigo = codigo;
            this.nome = nome;
            this.vagas = vagas;
        }

        public String getCodigo() {
            return codigo;
        }

        public String getNome() {
            return nome;
        }

        public int getVagas() {
            return vagas;
        }
    }

    public static List<Disciplina> carregar() throws Exception {
        List<Disciplina> disciplinas = new ArrayList<>();

        InputStream arquivo = CatalogoDisciplinas.class
                .getResourceAsStream("/disciplinas.txt");

        if (arquivo == null) {
            throw new Exception("Arquivo disciplinas.txt não encontrado.");
        }

        BufferedReader leitor = new BufferedReader(
                new InputStreamReader(arquivo));

        String linha;

        while ((linha = leitor.readLine()) != null) {
            String[] dados = linha.split(";");

            if (dados.length == 3) {
                disciplinas.add(new Disciplina(
                        dados[0],
                        dados[1],
                        Integer.parseInt(dados[2])
                ));
            }
        }

        leitor.close();
        return disciplinas;
    }

    public static void main(String[] args) throws Exception {
        for (Disciplina disciplina : carregar()) {
            System.out.println(
                    disciplina.getCodigo() + " - " +
                    disciplina.getNome() + " - " +
                    disciplina.getVagas() + " vagas"
            );
        }
    }
}
