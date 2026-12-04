
package br.edu.ufabc;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.apache.zookeeper.WatchedEvent;
import org.apache.zookeeper.Watcher;
import org.apache.zookeeper.ZooKeeper;

public class ConexaoZooKeeper {

    public static void main(String[] args) throws Exception {

        CountDownLatch conexao = new CountDownLatch(1);

        Watcher watcher = (WatchedEvent evento) -> {
            if (evento.getState() == Watcher.Event.KeeperState.SyncConnected) {
                conexao.countDown();
            }
        };

        ZooKeeper zk = new ZooKeeper("127.0.0.1:2181", 3000, watcher);

        if (conexao.await(5, TimeUnit.SECONDS)) {
            System.out.println("Conectado ao ZooKeeper!");

            System.out.println("Nós existentes: " +
                    zk.getChildren("/", false));
        } else {
            System.out.println("Não foi possível conectar ao ZooKeeper.");
        }

        zk.close();
    }
}
