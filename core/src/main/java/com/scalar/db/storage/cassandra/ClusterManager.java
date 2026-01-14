package com.scalar.db.storage.cassandra;

import static com.datastax.driver.core.Metadata.quoteIfNecessary;

import com.datastax.driver.core.Cluster;
import com.datastax.driver.core.KeyspaceMetadata;
import com.datastax.driver.core.Session;
import com.datastax.driver.core.TableMetadata;
import com.datastax.driver.core.policies.DCAwareRoundRobinPolicy;
import com.datastax.driver.core.policies.DefaultRetryPolicy;
import com.datastax.driver.core.policies.TokenAwarePolicy;
import com.google.common.annotations.VisibleForTesting;
import com.scalar.db.config.DatabaseConfig;
import java.util.Objects;
import javax.annotation.concurrent.ThreadSafe;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A cluster manager
 *
 * @author Hiroyuki Yamada
 */
@ThreadSafe
public class ClusterManager { // Cassandra集群管理器，负责创建和管理Cassandra集群连接和会话，是scalardb与Cassandra存储交互的核心组件，采用线程安全设计确保多线程环境下的安全性
  private static final Logger logger = LoggerFactory.getLogger(ClusterManager.class); // 日志记录器，用于记录集群管理过程中的关键信息和错误
  private static final int DEFAULT_CASSANDRA_PORT = 9042; // Cassandra默认端口号，当配置中未指定端口时使用此默认值
  private Cluster cluster; // Cassandra集群对象，封装了与Cassandra集群的底层连接和元数据访问
  private Session session; // Cassandra会话对象，用于执行CQL语句和与集群进行数据交互

  /**
   * Constructs a {@code ClusterManager} with the specified {@code Config}
   *
   * @param config database configuration needed to create a cluster
   */
  public ClusterManager(DatabaseConfig config) { // 构造函数，根据数据库配置初始化集群管理器，创建Cassandra集群连接和会话
    initialize(Objects.requireNonNull(config)); // 调用初始化方法，传入非空的配置对象来建立集群连接
  }

  @VisibleForTesting
  public ClusterManager(Cluster cluster, Session session) { // 测试用构造函数，直接注入已有的集群和会话对象，便于单元测试时模拟Cassandra连接
    this.cluster = cluster; // 将传入的集群对象赋值给成员变量
    this.session = session; // 将传入的会话对象赋值给成员变量
  }

  /**
   * Returns a session. It will create a session if it is not created yet.
   *
   * @return a {@code Session}
   */
  public Session getSession() { // 获取Cassandra会话对象，该会话用于执行所有CQL操作
    return session; // 返回已初始化的会话对象
  }

  /**
   * Returns a {@link TableMetadata} with the specified keyspace and table name
   *
   * @param keyspace keyspace name
   * @param table table name
   * @return {@code TableMetadata}
   */
  public TableMetadata getMetadata(String keyspace, String table) { // 获取指定keyspace和table的元数据信息，用于了解表的结构和配置
    KeyspaceMetadata metadata = cluster.getMetadata().getKeyspace(quoteIfNecessary(keyspace)); // 从集群元数据中获取指定keyspace的元数据，必要时对keyspace名称进行引号转义
    if (metadata == null) { // 检查keyspace元数据是否存在
      return null; // 如果keyspace不存在，返回null表示未找到
    }
    return metadata.getTable(quoteIfNecessary(table)); // 从keyspace元数据中获取指定表的元数据，必要时对表名进行引号转义
  }

  /** Closes the cluster. */
  public void close() { // 关闭集群连接，释放所有相关资源
    cluster.close(); // 调用集群对象的close方法，关闭与Cassandra集群的所有连接
  }

  private void initialize(DatabaseConfig config) { // 初始化方法，根据配置创建集群连接和会话
    cluster = getCluster(config); // 调用getCluster方法根据配置创建Cassandra集群对象
    session = cluster.connect(); // 通过集群对象建立连接会话，用于后续的CQL操作
    logger.info("Session to the cluster is created"); // 记录日志，表示会话创建成功
  }

  private Cluster getCluster(DatabaseConfig config) { // 根据配置创建并返回Cassandra集群对象，配置包括连接点、端口、认证等信息
    Cluster.Builder builder = // 创建集群构建器对象，用于配置各种集群参数
        Cluster.builder() // 使用Cassandra驱动提供的构建器模式创建集群
            .withClusterName("Scalar Cluster") // 设置集群名称为"Scalar Cluster"，便于识别和管理
            .addContactPoints(config.getContactPoints().toArray(new String[0])) // 添加Cassandra集群的接触点地址，这些是用于初始连接的节点地址
            .withPort( // 设置集群连接端口
                config.getContactPort() == 0 ? DEFAULT_CASSANDRA_PORT : config.getContactPort()) // 如果配置中端口为0则使用默认端口9042，否则使用配置的端口
            .withoutJMXReporting() // 禁用JMX报告功能，减少不必要的监控开销
            // .withCompression ?
            // .withPoolingOptions ?
            .withRetryPolicy(DefaultRetryPolicy.INSTANCE) // 设置重试策略为默认策略，在请求失败时自动重试
            .withLoadBalancingPolicy( // 设置负载均衡策略
                new TokenAwarePolicy(DCAwareRoundRobinPolicy.builder().build())); // 使用令牌感知策略包装数据中心感知的轮询策略，确保请求路由到正确的数据副本
    if (config.getUsername().isPresent() && config.getPassword().isPresent()) { // 检查配置中是否提供了用户名和密码
      builder.withCredentials(config.getUsername().get(), config.getPassword().get()); // 如果提供了认证信息，则配置用户名和密码用于身份验证
    }
    return builder.build(); // 构建并返回配置好的Cassandra集群对象
  }
}
