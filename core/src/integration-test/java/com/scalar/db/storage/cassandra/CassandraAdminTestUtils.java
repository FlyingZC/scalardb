package com.scalar.db.storage.cassandra;

import static com.datastax.driver.core.Metadata.quoteIfNecessary;

import com.datastax.driver.core.querybuilder.QueryBuilder;
import com.datastax.driver.core.schemabuilder.SchemaBuilder;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.util.AdminTestUtils;
import java.util.Properties;

public class CassandraAdminTestUtils extends AdminTestUtils { // Cassandra管理工具测试类，继承自AdminTestUtils，用于在集成测试中管理Cassandra数据库的命名空间、表和元数据操作
  private final ClusterManager clusterManager; // Cassandra集群管理器，负责管理Cassandra连接和会话，用于执行数据库操作
  private final String metadataKeyspace; // 存储ScalarDB元数据的Cassandra keyspace名称，用于管理命名空间和表的元数据信息

  public CassandraAdminTestUtils(Properties properties) { // 构造函数，接收数据库配置属性，初始化Cassandra管理工具，创建集群管理器和获取元数据keyspace
    super(properties); // 调用父类AdminTestUtils的构造函数，传入配置属性
    DatabaseConfig databaseConfig = new DatabaseConfig(properties); // 从Properties对象创建DatabaseConfig配置对象，用于配置数据库连接
    clusterManager = new ClusterManager(databaseConfig); // 使用数据库配置创建ClusterManager实例，管理Cassandra集群连接
    CassandraConfig cassandraConfig = new CassandraConfig(databaseConfig); // 创建Cassandra特定配置对象，获取Cassandra相关的配置参数
    metadataKeyspace = cassandraConfig.getMetadataKeyspace(); // 从Cassandra配置中获取存储元数据的keyspace名称
  }

  public CassandraAdminTestUtils(Properties properties, ClusterManager clusterManager) { // 构造函数，接收数据库配置属性和已创建的集群管理器，用于依赖注入场景
    super(properties); // 调用父类AdminTestUtils的构造函数，传入配置属性
    this.clusterManager = clusterManager; // 直接使用传入的ClusterManager实例，避免重复创建连接
    CassandraConfig cassandraConfig = new CassandraConfig(new DatabaseConfig(properties)); // 创建Cassandra配置对象，从properties中获取配置参数
    metadataKeyspace = cassandraConfig.getMetadataKeyspace(); // 从Cassandra配置中获取存储元数据的keyspace名称
  }

  @Override
  public void dropNamespacesTable() { // 重写父类方法，删除存储命名空间信息的表，用于清理测试环境中的命名空间元数据
    String dropTableQuery = // 构建删除表的CQL查询语句
        SchemaBuilder.dropTable( // 使用SchemaBuilder创建DROP TABLE语句
                quoteIfNecessary(metadataKeyspace), // 对元数据keyspace名称进行引号转义，防止保留字冲突
                quoteIfNecessary(CassandraAdmin.NAMESPACES_TABLE)) // 对命名空间表名进行引号转义，防止保留字冲突
            .getQueryString(); // 获取生成的CQL查询字符串
    clusterManager.getSession().execute(dropTableQuery); // 通过集群管理器获取Cassandra会话并执行删除表的查询
  }

  @Override
  public void truncateNamespacesTable() { // 重写父类方法，清空命名空间表中的所有数据，保留表结构，用于重置测试数据
    String truncateTableQuery = // 构建清空表的CQL查询语句
        QueryBuilder.truncate( // 使用QueryBuilder创建TRUNCATE语句
                quoteIfNecessary(metadataKeyspace), // 对元数据keyspace名称进行引号转义
                quoteIfNecessary(CassandraAdmin.NAMESPACES_TABLE)) // 对命名空间表名进行引号转义
            .getQueryString(); // 获取生成的CQL查询字符串
    clusterManager.getSession().execute(truncateTableQuery); // 通过集群管理器获取Cassandra会话并执行清空表的查询
  }

  @Override
  public void truncateMetadataTable() { // 重写父类方法，清空元数据表，Cassandra实现中此操作为空，因为元数据管理方式不同
    // Do nothing // Cassandra不需要单独的元数据表清空操作，保持空实现
  }

  @Override
  public void corruptMetadata(String namespace, String table) { // 重写父类方法，损坏指定表的元数据，用于测试元数据损坏场景，Cassandra实现中为空
    // Do nothing // Cassandra不需要单独的元数据损坏操作，保持空实现
  }

  @Override
  public void deleteMetadata(String namespace, String table) throws Exception { // 重写父类方法，删除指定表的元数据，用于测试元数据删除场景，Cassandra实现中为空
    // Do nothing // Cassandra不需要单独的元数据删除操作，保持空实现
  }

  @Override
  public void dropNamespace(String namespace) { // 重写父类方法，删除指定的命名空间（keyspace），用于清理测试环境
    String dropKeyspaceQuery = // 构建删除keyspace的CQL查询语句
        SchemaBuilder.dropKeyspace(quoteIfNecessary(namespace)).getQueryString(); // 使用SchemaBuilder创建DROP KEYSPACE语句，并对命名空间名称进行引号转义
    clusterManager.getSession().execute(dropKeyspaceQuery); // 通过集群管理器获取Cassandra会话并执行删除keyspace的查询
  }

  @Override
  public boolean namespaceExists(String namespace) { // 重写父类方法，检查指定的命名空间是否存在，用于验证测试环境状态
    return clusterManager.getSession().getCluster().getMetadata().getKeyspace(namespace) != null; // 通过集群元数据查询指定keyspace是否存在，返回布尔值
  }

  @Override
  public boolean tableExists(String namespace, String table) { // 重写父类方法，检查指定命名空间中的表是否存在，用于验证表创建和删除操作
    return clusterManager.getMetadata(namespace, table) != null; // 通过集群管理器获取指定命名空间和表的元数据，判断表是否存在
  }

  @Override
  public void dropTable(String namespace, String table) { // 重写父类方法，删除指定命名空间中的表，用于清理测试环境中的表
    String dropTableQuery = // 构建删除表的CQL查询语句
        SchemaBuilder.dropTable(quoteIfNecessary(namespace), quoteIfNecessary(table)) // 使用SchemaBuilder创建DROP TABLE语句，对命名空间和表名进行引号转义
            .getQueryString(); // 获取生成的CQL查询字符串
    clusterManager.getSession().execute(dropTableQuery); // 通过集群管理器获取Cassandra会话并执行删除表的查询
  }

  @Override
  public void dropMetadataTable() { // 重写父类方法，删除元数据表，Cassandra实现中此操作为空，因为元数据管理方式不同
    // Do nothing // Cassandra不需要单独的元数据表删除操作，保持空实现
  }

  @Override
  public void close() { // 重写父类方法，关闭资源，释放Cassandra连接，用于测试结束后的清理工作
    clusterManager.close(); // 关闭集群管理器，释放Cassandra连接和相关资源
  }
}