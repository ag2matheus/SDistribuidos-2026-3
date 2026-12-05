
package br.edu.ufabc;

public class ConfiguracaoZooKeeper {

    private static final String PADRAO = "127.0.0.1:2181";

    public static String obterServidor() {
        String servidor = System.getProperty("zookeeper.server");

        if (servidor == null || servidor.isBlank()) {
            servidor = System.getenv("ZOOKEEPER_SERVER");
        }

        if (servidor == null || servidor.isBlank()) {
            servidor = PADRAO;
        }

        return servidor;
    }
}
