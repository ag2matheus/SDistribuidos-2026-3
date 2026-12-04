
package br.edu.ufabc;

public class WorkerMatricula {

    public static void main(String[] args) throws Exception {
        String nome = args.length > 0 ? args[0] : "Worker";

        EstadoMatriculas controle = new EstadoMatriculas();
        FilaMatriculas fila = new FilaMatriculas();

        try {
            System.out.println(nome + " iniciado.");

            controle.aguardarAbertura();

            while (true) {
                String pedido = fila.consumir(controle);

                if (pedido == null) {
                    System.out.println(nome + " encerrou suas atividades.");
                    break;
                }

                System.out.println(nome + " processando: " + pedido);

                // Aqui será realizada a operação de matrícula.

                System.out.println(nome + " concluiu: " + pedido);
            }

        } finally {
            fila.fechar();
            controle.fechar();
        }
    }
}
