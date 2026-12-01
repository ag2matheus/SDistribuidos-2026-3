export ZK=~/mcta025/zookeeper-3.9.7-bin
echo "ZK=$ZK"
export CP_ZK=.:$ZK'/lib/zookeeper-3.9.7.jar':$ZK'/lib/zookeeper-jute-3.9.7.jar':$ZK'/lib/slf4j-api-2.0.13.jar':$ZK'/lib/logback-core-1.3.15.jar':$ZK'/lib/logback-classic-1.3.15.jar':$ZK'/lib/netty-handler-4.1.138.Final.jar'
echo "CP=$CP_ZK"
javac -cp $CP_ZK *.java
echo "***** Queue test - producer"
export SIZE=2
echo "Size = $SIZE"
java -cp $CP_ZK -Dlogback.configurationFile=file:$ZK/conf/logback.xml SyncPrimitive qTest localhost $SIZE p
