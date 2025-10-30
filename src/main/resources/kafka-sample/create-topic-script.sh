BROKER="172.20.240.254:9092"

sh kafka-topics.sh --create --bootstrap-server $BROKER --replication-factor 1 --partitions 3 --topic ifglife.premi.payments --if-not-exists
sh kafka-topics.sh --create --bootstrap-server $BROKER --replication-factor 1 --partitions 3 --topic ifglife.processed.payments --if-not-exists
sh kafka-topics.sh --create --bootstrap-server $BROKER --replication-factor 1 --partitions 3 --topic ifglife.dlq --if-not-exists