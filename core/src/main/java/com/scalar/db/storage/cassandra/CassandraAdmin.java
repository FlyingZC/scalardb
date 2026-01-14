package com.scalar.db.storage.cassandra;

import static com.datastax.driver.core.Metadata.quoteIfNecessary;
import static com.scalar.db.util.ScalarDbUtils.getFullTableName;

import com.datastax.driver.core.ClusteringOrder;
import com.datastax.driver.core.ColumnMetadata;
import com.datastax.driver.core.KeyspaceMetadata;
import com.datastax.driver.core.ResultSet;
import com.datastax.driver.core.Row;
import com.datastax.driver.core.querybuilder.QueryBuilder;
import com.datastax.driver.core.schemabuilder.Create;
import com.datastax.driver.core.schemabuilder.CreateIndex;
import com.datastax.driver.core.schemabuilder.CreateKeyspace;
import com.datastax.driver.core.schemabuilder.SchemaBuilder;
import com.datastax.driver.core.schemabuilder.SchemaBuilder.Direction;
import com.datastax.driver.core.schemabuilder.SchemaStatement;
import com.datastax.driver.core.schemabuilder.TableOptions.CompactionOptions;
import com.google.common.annotations.VisibleForTesting;
import com.google.inject.Inject;
import com.scalar.db.api.DistributedStorageAdmin;
import com.scalar.db.api.Scan;
import com.scalar.db.api.Scan.Ordering.Order;
import com.scalar.db.api.StorageInfo;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.api.VirtualTableInfo;
import com.scalar.db.api.VirtualTableJoinType;
import com.scalar.db.common.CoreError;
import com.scalar.db.common.StorageInfoImpl;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.DataType;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe
public class CassandraAdmin implements DistributedStorageAdmin { // Cassandra存储的管理类，负责命名空间、表、索引等元数据的管理操作，实现DistributedStorageAdmin接口，提供Cassandra特定的DDL操作

  public static final String REPLICATION_STRATEGY = "replication-strategy"; // 配置项键名：指定Cassandra的复制策略（SimpleStrategy或NetworkTopologyStrategy）
  public static final String COMPACTION_STRATEGY = "compaction-strategy"; // 配置项键名：指定Cassandra表的压缩策略（STCS、LCS或TWCS）
  public static final String REPLICATION_FACTOR = "replication-factor"; // 配置项键名：指定Cassandra的复制因子，即数据副本数量
  public static final String NAMESPACES_TABLE = "namespaces"; // 元数据表名：用于存储所有用户创建的命名空间名称
  public static final String NAMESPACES_NAME_COL = "name"; // 元数据表列名：存储命名空间名称的列
  private static final String DEFAULT_REPLICATION_FACTOR = "3"; // 默认复制因子：当用户未指定时使用3个副本
  @VisibleForTesting static final String INDEX_NAME_PREFIX = "index"; // 索引名称前缀：用于生成二级索引的名称，格式为表名_index_列名
  private static final StorageInfo STORAGE_INFO = // 存储信息常量：描述Cassandra存储的特性，包括存储类型、原子性单位、最大变更数和是否支持事务
      new StorageInfoImpl(
          "cassandra", // 存储类型标识为cassandra
          StorageInfo.MutationAtomicityUnit.PARTITION, // 原子性单位为分区级别，同一分区的变更具有原子性
          // No limit on the number of mutations
          Integer.MAX_VALUE, // 对单次操作的变更数量无限制
          false); // 不支持事务

  private final ClusterManager clusterManager; // Cassandra集群管理器，负责管理Cassandra会话和连接
  private final String metadataKeyspace; // 元数据键空间名称：用于存储ScalarDB的元数据表（如namespaces表）

  @Inject
  public CassandraAdmin(DatabaseConfig config) { // 构造函数：使用依赖注入方式创建CassandraAdmin实例，接收数据库配置
    this(new ClusterManager(config), config); // 委托给另一个构造函数，创建ClusterManager并传入配置
  }

  CassandraAdmin(ClusterManager clusterManager, DatabaseConfig config) { // 内部构造函数：接收ClusterManager和配置，用于测试和内部创建
    this.clusterManager = clusterManager; // 保存集群管理器引用
    CassandraConfig cassandraConfig = new CassandraConfig(config); // 创建Cassandra特定的配置对象
    metadataKeyspace = cassandraConfig.getMetadataKeyspace(); // 从配置中获取元数据键空间名称
  }

  @Override
  public void createTable( // 创建表方法：在指定命名空间中创建表，包含所有列、分区键、聚集键和二级索引
      String namespace, String table, TableMetadata metadata, Map<String, String> options) // 参数：命名空间、表名、表元数据（包含列定义、键定义等）、配置选项
      throws ExecutionException { // 可能抛出执行异常
    for (String column : metadata.getColumnNames()) { // 遍历表中的所有列
      if (metadata.getColumnDataTypes().get(column).equals(DataType.TIMESTAMP)) { // 检查列类型是否为TIMESTAMP
        throw new UnsupportedOperationException( // Cassandra不支持TIMESTAMP类型，抛出不支持异常
            CoreError.CASSANDRA_TIMESTAMP_TYPE_NOT_SUPPORTED.buildMessage(column));
      }
    }
    try { // 尝试执行表创建操作
      createNamespacesTableIfNotExists(); // 确保元数据键空间中的namespaces表存在
      createTableInternal(namespace, table, metadata, false, options); // 调用内部方法创建表，ifNotExists为false
      createSecondaryIndexes(namespace, table, metadata.getSecondaryIndexNames(), false); // 创建所有二级索引
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException( // 转换为执行异常
          String.format("Creating the %s table failed", getFullTableName(namespace, table)), e); // 格式化错误消息
    }
  }

  @Override
  public void createNamespace(String namespace, Map<String, String> options) // 创建命名空间方法：创建Cassandra keyspace，并更新元数据表
      throws ExecutionException { // 可能抛出执行异常
    try { // 尝试执行命名空间创建操作
      createKeyspace(namespace, options, false); // 创建用户指定的keyspace，ifNotExists为false
      createKeyspace(metadataKeyspace, options, true); // 创建或确保元数据keyspace存在
      createNamespacesTableIfNotExists(); // 确保namespaces元数据表存在
      upsertIntoNamespacesTable(namespace); // 将新创建的命名空间名称插入元数据表
    } catch (IllegalArgumentException e) { // 捕获非法参数异常
      // thrown by ReplicationStrategy.fromString() when the given replication strategy is unknown
      throw e; // 当复制策略未知时，由ReplicationStrategy.fromString()抛出，直接重新抛出
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException(String.format("Creating the %s keyspace failed", namespace), e); // 转换为执行异常
    }
  }

  private void createKeyspace(String keyspace, Map<String, String> options, boolean ifNotExists) { // 创建keyspace内部方法：构建并执行CQL语句创建keyspace
    CreateKeyspace query = SchemaBuilder.createKeyspace(quoteIfNecessary(keyspace)); // 使用SchemaBuilder创建创建keyspace语句
    if (ifNotExists) { // 如果需要IF NOT EXISTS语义
      query = query.ifNotExists(); // 添加IF NOT EXISTS子句
    }
    Map<String, Object> replicationOptions = prepareReplicationOptions(options); // 准备复制选项配置
    String queryString = query.with().replication(replicationOptions).getQueryString(); // 构建完整的CQL语句字符串

    clusterManager.getSession().execute(queryString); // 通过集群管理器的会话执行CQL语句
  }

  private Map<String, Object> prepareReplicationOptions(Map<String, String> options) { // 准备复制选项方法：根据配置生成Cassandra复制策略的选项映射
    String replicationFactor = options.getOrDefault(REPLICATION_FACTOR, DEFAULT_REPLICATION_FACTOR); // 获取复制因子，默认为3
    ReplicationStrategy replicationStrategy = // 获取复制策略
        options.containsKey(REPLICATION_STRATEGY) // 如果配置中指定了复制策略
            ? ReplicationStrategy.fromString(options.get(REPLICATION_STRATEGY)) // 则解析指定的策略
            : ReplicationStrategy.SIMPLE_STRATEGY; // 否则使用默认的SimpleStrategy
    Map<String, Object> replicationOptions = new LinkedHashMap<>(); // 创建有序映射存储复制选项
    if (replicationStrategy == ReplicationStrategy.SIMPLE_STRATEGY) { // 如果是SimpleStrategy
      replicationOptions.put("class", ReplicationStrategy.SIMPLE_STRATEGY.toString()); // 设置策略类名
      replicationOptions.put("replication_factor", replicationFactor); // 设置复制因子
    } else if (replicationStrategy == ReplicationStrategy.NETWORK_TOPOLOGY_STRATEGY) { // 如果是NetworkTopologyStrategy
      replicationOptions.put("class", ReplicationStrategy.NETWORK_TOPOLOGY_STRATEGY.toString()); // 设置策略类名
      replicationOptions.put("dc1", replicationFactor); // 为数据中心dc1设置复制因子
    }
    return replicationOptions; // 返回复制选项映射
  }

  private void upsertIntoNamespacesTable(String keyspace) { // 插入或更新元数据表方法：将keyspace名称插入元数据表
    // Cassandra insert behaves like an upsert
    String insertQuery = // 构建INSERT CQL语句
        QueryBuilder.insertInto( // 使用QueryBuilder构建INSERT语句
                quoteIfNecessary(metadataKeyspace), quoteIfNecessary(NAMESPACES_TABLE)) // 指定元数据键空间和表名
            .value(NAMESPACES_NAME_COL, keyspace) // 设置name列的值为keyspace名称
            .toString(); // 转换为CQL字符串
    clusterManager.getSession().execute(insertQuery); // 执行INSERT语句（在Cassandra中INSERT具有upsert语义）
  }

  @Override
  public void dropTable(String namespace, String table) throws ExecutionException { // 删除表方法：从Cassandra中删除指定表
    try { // 尝试执行表删除操作
      String dropTableQuery = // 构建DROP TABLE CQL语句
          SchemaBuilder.dropTable(quoteIfNecessary(namespace), quoteIfNecessary(table)) // 使用SchemaBuilder构建DROP TABLE语句
              .getQueryString(); // 转换为CQL字符串
      clusterManager.getSession().execute(dropTableQuery); // 执行DROP TABLE语句

      dropMetadataKeyspaceIfEmpty(); // 检查元数据keyspace是否为空，如果为空则删除
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException( // 转换为执行异常
          String.format("Dropping the %s table failed", getFullTableName(namespace, table)), e); // 格式化错误消息
    }
  }

  @Override
  public void dropNamespace(String namespace) throws ExecutionException { // 删除命名空间方法：从Cassandra中删除keyspace并清理元数据
    try { // 尝试执行命名空间删除操作
      dropKeyspace(namespace); // 删除用户指定的keyspace
      deleteFromNamespacesTable(namespace); // 从元数据表中删除该命名空间的记录
      dropMetadataKeyspaceIfEmpty(); // 检查元数据keyspace是否为空，如果为空则删除
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException(String.format("Dropping the %s keyspace failed", namespace), e); // 转换为执行异常
    }
  }

  private void dropKeyspace(String keyspace) { // 删除keyspace内部方法：构建并执行DROP KEYSPACE CQL语句
    String dropKeyspaceQuery = // 构建DROP KEYSPACE CQL语句
        SchemaBuilder.dropKeyspace(quoteIfNecessary(keyspace)).getQueryString(); // 使用SchemaBuilder构建DROP KEYSPACE语句
    clusterManager.getSession().execute(dropKeyspaceQuery); // 执行DROP KEYSPACE语句
  }

  private void deleteFromNamespacesTable(String keyspace) { // 从元数据表删除记录方法：从namespaces表中删除指定keyspace的记录
    String deleteQuery = // 构建DELETE CQL语句
        QueryBuilder.delete() // 使用QueryBuilder构建DELETE语句
            .from(quoteIfNecessary(metadataKeyspace), quoteIfNecessary(NAMESPACES_TABLE)) // 指定元数据键空间和表名
            .where(QueryBuilder.eq(NAMESPACES_NAME_COL, keyspace)) // 设置WHERE条件，匹配name列
            .toString(); // 转换为CQL字符串
    clusterManager.getSession().execute(deleteQuery); // 执行DELETE语句
  }

  @Override
  public void truncateTable(String namespace, String table) throws ExecutionException { // 清空表方法：删除表中的所有数据但保留表结构
    String truncateTableQuery = // 构建TRUNCATE TABLE CQL语句
        QueryBuilder.truncate(quoteIfNecessary(namespace), quoteIfNecessary(table)) // 使用QueryBuilder构建TRUNCATE语句
            .getQueryString(); // 转换为CQL字符串
    try { // 尝试执行表清空操作
      clusterManager.getSession().execute(truncateTableQuery); // 执行TRUNCATE TABLE语句
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException( // 转换为执行异常
          String.format("Truncating the %s table failed", getFullTableName(namespace, table)), e); // 格式化错误消息
    }
  }

  @Override
  public void createIndex( // 创建索引方法：在指定表的列上创建二级索引
      String namespace, String table, String columnName, Map<String, String> options) // 参数：命名空间、表名、列名、配置选项
      throws ExecutionException { // 可能抛出执行异常
    createIndexInternal(namespace, table, columnName, false); // 调用内部方法创建索引，ifNotExists为false
  }

  public void createIndexInternal( // 创建索引内部方法：构建并执行CREATE INDEX CQL语句
      String namespace, String table, String columnName, boolean ifNotExists) // 参数：命名空间、表名、列名、是否使用IF NOT EXISTS
      throws ExecutionException { // 可能抛出执行异常
    String indexName = getIndexName(table, columnName); // 生成索引名称，格式为表名_index_列名
    CreateIndex createIndex = SchemaBuilder.createIndex(indexName); // 使用SchemaBuilder创建CREATE INDEX语句
    if (ifNotExists) { // 如果需要IF NOT EXISTS语义
      createIndex = createIndex.ifNotExists(); // 添加IF NOT EXISTS子句
    }
    SchemaStatement createIndexStatement = // 构建完整的索引创建语句
        createIndex
            .onTable(quoteIfNecessary(namespace), quoteIfNecessary(table)) // 指定要创建索引的表
            .andColumn(quoteIfNecessary(columnName)); // 指定要创建索引的列

    try { // 尝试执行索引创建操作
      clusterManager.getSession().execute(createIndexStatement.getQueryString()); // 执行CREATE INDEX语句
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException( // 转换为执行异常
          String.format( // 格式化错误消息
              "Creating the secondary index on the %s column of the %s table failed", // 错误消息模板
              columnName, getFullTableName(namespace, table)), // 填充列名和完整表名
          e); // 传递原始异常
    }
  }

  @Override
  public void dropIndex(String namespace, String table, String columnName) // 删除索引方法：删除指定列上的二级索引
      throws ExecutionException { // 可能抛出执行异常
    String indexName = getIndexName(table, columnName); // 获取索引名称
    SchemaStatement dropIndex = SchemaBuilder.dropIndex(quoteIfNecessary(namespace), indexName); // 构建DROP INDEX语句
    try { // 尝试执行索引删除操作
      clusterManager.getSession().execute(dropIndex.getQueryString()); // 执行DROP INDEX语句
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException( // 转换为执行异常
          String.format( // 格式化错误消息
              "Dropping the secondary index on the %s column of the %s table failed", // 错误消息模板
              columnName, getFullTableName(namespace, table)), // 填充列名和完整表名
          e); // 传递原始异常
    }
  }

  private String getIndexName(String table, String columnName) { // 生成索引名称方法：根据表名和列名生成唯一的索引名称
    return String.format("%s_%s_%s", table, INDEX_NAME_PREFIX, columnName); // 返回格式为"表名_index_列名"的索引名称
  }

  @Override
  public TableMetadata getTableMetadata(String namespace, String table) throws ExecutionException { // 获取表元数据方法：从Cassandra获取表的元数据信息
    try { // 尝试获取表元数据
      com.datastax.driver.core.TableMetadata metadata = // 从集群管理器获取Cassandra的表元数据
          clusterManager.getMetadata(namespace, table);
      if (metadata == null) { // 如果表不存在
        return null; // 返回null
      }
      return createTableMetadata(metadata); // 将Cassandra元数据转换为ScalarDB的TableMetadata对象
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException( // 转换为执行异常
          String.format( // 格式化错误消息
              "Getting a table metadata for the %s table failed", // 错误消息模板
              getFullTableName(namespace, table)), // 填充完整表名
          e); // 传递原始异常
    }
  }

  private TableMetadata createTableMetadata(com.datastax.driver.core.TableMetadata metadata) // 创建表元数据方法：将Cassandra的TableMetadata转换为ScalarDB的TableMetadata
      throws ExecutionException { // 可能抛出执行异常
    TableMetadata.Builder builder = TableMetadata.newBuilder(); // 创建TableMetadata构建器
    for (ColumnMetadata column : metadata.getColumns()) { // 遍历表中的所有列
      builder.addColumn(column.getName(), fromCassandraDataType(column.getType().getName())); // 添加列名和转换后的数据类型
    }
    metadata.getPartitionKey().forEach(c -> builder.addPartitionKey(c.getName())); // 将所有分区键列添加到构建器
    for (int i = 0; i < metadata.getClusteringColumns().size(); i++) { // 遍历所有聚集键列
      String clusteringColumnName = metadata.getClusteringColumns().get(i).getName(); // 获取聚集键列名
      ClusteringOrder clusteringOrder = metadata.getClusteringOrder().get(i); // 获取聚集键的排序方向
      builder.addClusteringKey(clusteringColumnName, convertOrder(clusteringOrder)); // 添加聚集键列名和转换后的排序方向
    }
    metadata
        .getIndexes() // 获取所有索引
        .forEach(i -> builder.addSecondaryIndex(unquoteIfNecessary(i.getTarget()))); // 将每个索引目标列名添加为二级索引
    return builder.build(); // 构建并返回TableMetadata对象
  }

  @Override
  public void importTable( // 导入表方法：将现有表导入ScalarDB管理
      String namespace, // 命名空间
      String table, // 表名
      Map<String, String> options, // 配置选项
      Map<String, DataType> overrideColumnsType) { // 列类型覆盖映射
    throw new UnsupportedOperationException( // Cassandra不支持导入表操作
        CoreError.CASSANDRA_IMPORT_NOT_SUPPORTED.buildMessage()); // 抛出不支持异常
  }

  private Scan.Ordering.Order convertOrder(ClusteringOrder clusteringOrder) { // 转换排序方向方法：将Cassandra的ClusteringOrder转换为ScalarDB的Order
    switch (clusteringOrder) { // 根据Cassandra的排序方向进行转换
      case ASC: // 如果是升序
        return Scan.Ordering.Order.ASC; // 返回ScalarDB的升序
      case DESC: // 如果是降序
        return Scan.Ordering.Order.DESC; // 返回ScalarDB的降序
      default: // 其他情况
        throw new AssertionError(); // 抛出断言错误，表示不应出现此情况
    }
  }

  @Override
  public Set<String> getNamespaceTableNames(String namespace) throws ExecutionException { // 获取命名空间中的所有表名方法
    try { // 尝试获取表名列表
      KeyspaceMetadata keyspace = // 从集群元数据中获取keyspace元数据
          clusterManager
              .getSession()
              .getCluster()
              .getMetadata()
              .getKeyspace(quoteIfNecessary(namespace));
      if (keyspace == null) { // 如果keyspace不存在
        return Collections.emptySet(); // 返回空集合
      }
      return keyspace.getTables().stream() // 获取表集合并转换为流
          .map(com.datastax.driver.core.TableMetadata::getName) // 提取每个表的名称
          .collect(Collectors.toSet()); // 收集为Set集合返回
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException( // 转换为执行异常
          String.format("Retrieving the table names of the %s keyspace failed", namespace), e); // 格式化错误消息
    }
  }

  @Override
  public boolean namespaceExists(String namespace) throws ExecutionException { // 检查命名空间是否存在方法
    try { // 尝试检查命名空间存在性
      if (clusterManager.getMetadata(metadataKeyspace, NAMESPACES_TABLE) == null) { // 如果元数据表不存在
        return false; // 返回false
      }

      String query = // 构建SELECT CQL语句
          QueryBuilder.select(NAMESPACES_NAME_COL) // 选择name列
              .from(quoteIfNecessary(metadataKeyspace), quoteIfNecessary(NAMESPACES_TABLE)) // 从元数据表查询
              .where(QueryBuilder.eq(NAMESPACES_NAME_COL, namespace)) // 设置WHERE条件，匹配name列
              .toString(); // 转换为CQL字符串
      ResultSet resultSet = clusterManager.getSession().execute(query); // 执行查询

      return resultSet.one() != null; // 如果查询结果至少有一行，则返回true
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException( // 转换为执行异常
          String.format("Checking if the %s keyspace exists failed", namespace), e); // 格式化错误消息
    }
  }

  @Override
  public void repairNamespace(String namespace, Map<String, String> options) // 修复命名空间方法：确保命名空间和元数据正确存在
      throws ExecutionException { // 可能抛出执行异常
    try { // 尝试执行命名空间修复操作
      createKeyspace(namespace, options, true); // 创建或确保keyspace存在（IF NOT EXISTS）
      createKeyspace(metadataKeyspace, options, true); // 创建或确保元数据keyspace存在
      createNamespacesTableIfNotExists(); // 确保namespaces元数据表存在
      upsertIntoNamespacesTable(namespace); // 将命名空间名称插入元数据表
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException(String.format("Repairing the %s keyspace failed", namespace), e); // 转换为执行异常
    }
  }

  @Override
  public void repairTable( // 修复表方法：确保表和索引正确存在
      String namespace, String table, TableMetadata metadata, Map<String, String> options) // 参数：命名空间、表名、表元数据、配置选项
      throws ExecutionException { // 可能抛出执行异常
    try { // 尝试执行表修复操作
      createTableInternal(namespace, table, metadata, true, options); // 创建或确保表存在（IF NOT EXISTS）
      createSecondaryIndexes(namespace, table, metadata.getSecondaryIndexNames(), true); // 创建或确保二级索引存在
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException( // 转换为执行异常
          String.format("Repairing the %s table failed", getFullTableName(namespace, table)), e); // 格式化错误消息
    }
  }

  @Override
  public void addNewColumnToTable( // 向表添加新列方法
      String namespace, String table, String columnName, DataType columnType) // 参数：命名空间、表名、列名、列数据类型
      throws ExecutionException { // 可能抛出执行异常
    if (columnType == DataType.TIMESTAMP) { // 如果列类型为TIMESTAMP
      throw new UnsupportedOperationException( // Cassandra不支持TIMESTAMP类型
          CoreError.CASSANDRA_TIMESTAMP_TYPE_NOT_SUPPORTED.buildMessage(columnName)); // 抛出不支持异常
    }
    try { // 尝试执行添加列操作
      String alterTableQuery = // 构建ALTER TABLE ... ADD COLUMN CQL语句
          SchemaBuilder.alterTable(quoteIfNecessary(namespace), quoteIfNecessary(table)) // 指定要修改的表
              .addColumn(quoteIfNecessary(columnName)) // 添加新列
              .type(toCassandraDataType(columnType)) // 指定列的数据类型
              .getQueryString(); // 转换为CQL字符串

      clusterManager.getSession().execute(alterTableQuery); // 执行ALTER TABLE语句
    } catch (IllegalArgumentException e) { // 捕获非法参数异常
      throw e; // 直接重新抛出
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException( // 转换为执行异常
          String.format( // 格式化错误消息
              "Adding the new %s column to the %s table failed", // 错误消息模板
              columnName, getFullTableName(namespace, table)), // 填充列名和完整表名
          e); // 传递原始异常
    }
  }

  @Override
  public void dropColumnFromTable(String namespace, String table, String columnName) // 从表删除列方法
      throws ExecutionException { // 可能抛出执行异常
    try { // 尝试执行删除列操作
      String alterTableQuery = // 构建ALTER TABLE ... DROP COLUMN CQL语句
          SchemaBuilder.alterTable(quoteIfNecessary(namespace), quoteIfNecessary(table)) // 指定要修改的表
              .dropColumn(quoteIfNecessary(columnName)) // 删除指定列
              .getQueryString(); // 转换为CQL字符串

      clusterManager.getSession().execute(alterTableQuery); // 执行ALTER TABLE语句
    } catch (IllegalArgumentException e) { // 捕获非法参数异常
      throw e; // 直接重新抛出
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException( // 转换为执行异常
          String.format( // 格式化错误消息
              "Dropping the %s column from the %s table failed", // 错误消息模板
              columnName, getFullTableName(namespace, table)), // 填充列名和完整表名
          e); // 传递原始异常
    }
  }

  @Override
  public void renameColumn( // 重命名列方法：Cassandra只支持重命名主键列
      String namespace, String table, String oldColumnName, String newColumnName) // 参数：命名空间、表名、旧列名、新列名
      throws ExecutionException { // 可能抛出执行异常
    try { // 尝试执行重命名列操作
      TableMetadata tableMetadata = getTableMetadata(namespace, table); // 获取表元数据
      assert tableMetadata != null; // 断言表元数据不为null
      if (!tableMetadata.getPartitionKeyNames().contains(oldColumnName) // 如果列不是分区键
          && !tableMetadata.getClusteringKeyNames().contains(oldColumnName)) { // 且列不是聚集键
        throw new IllegalArgumentException( // Cassandra不支持重命名非主键列
            CoreError.CASSANDRA_RENAME_NON_PRIMARY_KEY_COLUMN_NOT_SUPPORTED.buildMessage()); // 抛出非法参数异常
      }
      String alterTableQuery = // 构建ALTER TABLE ... RENAME COLUMN CQL语句
          SchemaBuilder.alterTable(quoteIfNecessary(namespace), quoteIfNecessary(table)) // 指定要修改的表
              .renameColumn(quoteIfNecessary(oldColumnName)) // 重命名旧列
              .to(quoteIfNecessary(newColumnName)) // 为新列名
              .getQueryString(); // 转换为CQL字符串

      clusterManager.getSession().execute(alterTableQuery); // 执行ALTER TABLE语句
      if (tableMetadata.getSecondaryIndexNames().contains(oldColumnName)) { // 如果旧列上有二级索引
        // Cassandra does not support renaming indexes
        dropIndex(namespace, table, oldColumnName); // 删除旧索引
        createIndex(namespace, table, newColumnName, Collections.emptyMap()); // 在新列名上创建索引
      }
    } catch (IllegalArgumentException e) { // 捕获非法参数异常
      throw e; // 直接重新抛出
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException( // 转换为执行异常
          String.format( // 格式化错误消息
              "Renaming the %s column to %s in the %s table failed", // 错误消息模板
              oldColumnName, newColumnName, getFullTableName(namespace, table)), // 填充旧列名、新列名和完整表名
          e); // 传递原始异常
    }
  }

  @Override
  public void alterColumnType( // 修改列类型方法
      String namespace, String table, String columnName, DataType newColumnType) // 参数：命名空间、表名、列名、新数据类型
      throws ExecutionException { // 可能抛出执行异常
    throw new UnsupportedOperationException( // Cassandra不支持修改列类型
        CoreError.CASSANDRA_ALTER_COLUMN_TYPE_NOT_SUPPORTED.buildMessage()); // 抛出不支持异常
  }

  @Override
  public void renameTable(String namespace, String oldTableName, String newTableName) // 重命名表方法
      throws ExecutionException { // 可能抛出执行异常
    throw new UnsupportedOperationException( // Cassandra不支持重命名表
        CoreError.CASSANDRA_RENAME_TABLE_NOT_SUPPORTED.buildMessage()); // 抛出不支持异常
  }

  @Override
  public Set<String> getNamespaceNames() throws ExecutionException { // 获取所有命名空间名称方法
    try { // 尝试获取命名空间名称列表
      if (clusterManager.getMetadata(metadataKeyspace, NAMESPACES_TABLE) == null) { // 如果元数据表不存在
        return Collections.emptySet(); // 返回空集合
      }

      Set<String> keyspaceNames = new HashSet<>(); // 创建集合存储命名空间名称
      String selectQuery = // 构建SELECT CQL语句
          QueryBuilder.select(NAMESPACES_NAME_COL) // 选择name列
              .from(quoteIfNecessary(metadataKeyspace), quoteIfNecessary(NAMESPACES_TABLE)) // 从元数据表查询
              .getQueryString(); // 转换为CQL字符串
      for (Row row : clusterManager.getSession().execute(selectQuery).all()) { // 遍历查询结果的所有行
        keyspaceNames.add(row.getString(NAMESPACES_NAME_COL)); // 提取name列的值并添加到集合
      }

      return keyspaceNames; // 返回命名空间名称集合
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException("Retrieving the existing keyspace names failed", e); // 转换为执行异常
    }
  }

  @Override
  public void upgrade(Map<String, String> options) throws ExecutionException { // 升级方法：确保元数据keyspace和namespaces表存在，并同步所有用户keyspace
    try { // 尝试执行升级操作
      createKeyspace(metadataKeyspace, options, true); // 创建或确保元数据keyspace存在
      createNamespacesTableIfNotExists(); // 确保namespaces元数据表存在
      // Retrieve user keyspace and filter out system ones. A downside is that this may include
      // keyspace not created by ScalarDB.
      Set<String> userKeyspaces = // 获取所有用户keyspace，过滤掉系统keyspace
          clusterManager.getSession().getCluster().getMetadata().getKeyspaces().stream() // 获取所有keyspace并转换为流
              .map(KeyspaceMetadata::getName) // 提取keyspace名称
              .filter(name -> !name.startsWith("system") && !name.equals(metadataKeyspace)) // 过滤掉system开头的keyspace和元数据keyspace
              .collect(Collectors.toSet()); // 收集为Set集合
      for (String userKeyspace : userKeyspaces) { // 遍历所有用户keyspace
        upsertIntoNamespacesTable(userKeyspace); // 将keyspace名称插入元数据表
      }
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException("Upgrading the ScalarDB environment failed", e); // 转换为执行异常
    }
  }

  private void createNamespacesTableIfNotExists() { // 创建namespaces表方法（如果不存在）
    if (clusterManager.getMetadata(metadataKeyspace, NAMESPACES_TABLE) != null) { // 如果namespaces表已存在
      return; // 直接返回
    }

    String createTableQuery = // 构建CREATE TABLE CQL语句
        SchemaBuilder.createTable( // 使用SchemaBuilder创建表
                quoteIfNecessary(metadataKeyspace), quoteIfNecessary(NAMESPACES_TABLE)) // 指定元数据键空间和表名
            .addPartitionKey(NAMESPACES_NAME_COL, com.datastax.driver.core.DataType.text()) // 添加name列作为分区键，类型为text
            .getQueryString(); // 转换为CQL字符串
    clusterManager.getSession().execute(createTableQuery); // 执行CREATE TABLE语句

    // Insert the system namespace to the namespaces table
    upsertIntoNamespacesTable(metadataKeyspace); // 将元数据keyspace名称插入namespaces表
  }

  private void dropMetadataKeyspaceIfEmpty() { // 如果元数据keyspace为空则删除方法
    String selectQuery = // 构建SELECT CQL语句
        QueryBuilder.select(NAMESPACES_NAME_COL) // 选择name列
            .from(quoteIfNecessary(metadataKeyspace), quoteIfNecessary(NAMESPACES_TABLE)) // 从namespaces表查询
            .limit(2) // 限制返回最多2行
            .getQueryString(); // 转换为CQL字符串
    List<Row> rows = clusterManager.getSession().execute(selectQuery).all(); // 执行查询并获取所有结果行

    boolean onlyMetadataNamespaceLeft = // 检查是否只剩下元数据keyspace
        rows.size() == 1 && rows.get(0).getString(NAMESPACES_NAME_COL).equals(metadataKeyspace); // 只有一行且值为元数据keyspace名称
    if (!onlyMetadataNamespaceLeft) { // 如果不只剩余元数据keyspace
      return; // 直接返回，不删除
    }

    // Drop the metadata keyspace if there is only the namespaces table left
    KeyspaceMetadata keyspace = // 获取元数据keyspace的元数据
        clusterManager
            .getSession()
            .getCluster()
            .getMetadata()
            .getKeyspace(quoteIfNecessary(metadataKeyspace));
    if (keyspace == null) { // 如果keyspace不存在
      return; // 直接返回
    }
    Collection<com.datastax.driver.core.TableMetadata> tables = keyspace.getTables(); // 获取keyspace中的所有表
    if (tables.size() == 1 && tables.iterator().next().getName().equals(NAMESPACES_TABLE)) { // 如果只有一个表且是namespaces表
      dropKeyspace(metadataKeyspace); // 删除元数据keyspace
    }
  }

  @VisibleForTesting
  void createTableInternal( // 创建表内部方法：构建并执行CREATE TABLE CQL语句
      String keyspace, // keyspace名称
      String table, // 表名
      TableMetadata metadata, // 表元数据
      boolean ifNotExists, // 是否使用IF NOT EXISTS
      Map<String, String> options) // 配置选项
      throws ExecutionException { // 可能抛出执行异常
    Create createTable = // 使用SchemaBuilder创建CREATE TABLE语句
        SchemaBuilder.createTable(quoteIfNecessary(keyspace), quoteIfNecessary(table));
    if (ifNotExists) { // 如果需要IF NOT EXISTS语义
      createTable = createTable.ifNotExists(); // 添加IF NOT EXISTS子句
    }
    // Add columns
    for (String pk : metadata.getPartitionKeyNames()) { // 遍历所有分区键列
      createTable = // 添加分区键列
          createTable.addPartitionKey(
              quoteIfNecessary(pk), toCassandraDataType(metadata.getColumnDataType(pk))); // 指定列名和数据类型
    }
    for (String ck : metadata.getClusteringKeyNames()) { // 遍历所有聚集键列
      createTable = // 添加聚集键列
          createTable.addClusteringColumn(
              quoteIfNecessary(ck), toCassandraDataType(metadata.getColumnDataType(ck))); // 指定列名和数据类型
    }
    for (String column : metadata.getColumnNames()) { // 遍历所有列
      if (metadata.getPartitionKeyNames().contains(column) // 如果列是分区键
          || metadata.getClusteringKeyNames().contains(column)) { // 或列是聚集键
        continue; // 跳过，因为已经添加过
      }
      createTable = // 添加普通列
          createTable.addColumn(
              quoteIfNecessary(column), toCassandraDataType(metadata.getColumnDataType(column))); // 指定列名和数据类型
    }
    // Add clustering order
    Create.Options createTableWithOptions = createTable.withOptions(); // 获取表选项构建器
    for (String ck : metadata.getClusteringKeyNames()) { // 遍历所有聚集键列
      Direction direction = // 确定排序方向
          metadata.getClusteringOrder(ck) == Order.ASC ? Direction.ASC : Direction.DESC; // 根据元数据中的排序方向转换为Cassandra的Direction
      createTableWithOptions = // 设置聚集键的排序方向
          createTableWithOptions.clusteringOrder(quoteIfNecessary(ck), direction); // 指定列名和排序方向
    }
    // Add compaction strategy
    CompactionStrategy compactionStrategy = // 获取压缩策略
        CompactionStrategy.valueOf( // 从配置中解析压缩策略枚举
            options
                .getOrDefault(COMPACTION_STRATEGY, CompactionStrategy.STCS.toString()) // 获取压缩策略配置，默认为STCS
                .toUpperCase(Locale.ROOT)); // 转换为大写

    CompactionOptions<?> strategy; // 压缩选项对象
    switch (compactionStrategy) { // 根据压缩策略类型创建对应的压缩选项
      case LCS: // 如果是LeveledCompactionStrategy
        strategy = SchemaBuilder.leveledStrategy(); // 创建LCS压缩选项
        break;
      case TWCS: // 如果是TimeWindowCompactionStrategy
        strategy = SchemaBuilder.timeWindowCompactionStrategy(); // 创建TWCS压缩选项
        break;
      default: // 默认情况
        strategy = SchemaBuilder.sizedTieredStategy(); // 创建STCS压缩选项
    }
    createTableWithOptions = createTableWithOptions.compactionOptions(strategy); // 设置压缩策略选项

    try { // 尝试执行表创建操作
      clusterManager.getSession().execute(createTableWithOptions.getQueryString()); // 执行完整的CREATE TABLE语句
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException( // 转换为执行异常
          String.format("Creating the %s table failed", getFullTableName(keyspace, table)), e); // 格式化错误消息
    }
  }

  @VisibleForTesting
  void createSecondaryIndexes( // 创建二级索引内部方法：为指定的列集合创建二级索引
      String keyspace, String table, Set<String> secondaryIndexNames, boolean ifNotExists) // 参数：keyspace、表名、二级索引列名集合、是否使用IF NOT EXISTS
      throws ExecutionException { // 可能抛出执行异常
    for (String name : secondaryIndexNames) { // 遍历所有需要创建索引的列名
      createIndexInternal(keyspace, table, name, ifNotExists); // 调用内部方法创建每个索引
    }
  }

  @Override
  public StorageInfo getStorageInfo(String namespace) { // 获取存储信息方法：返回Cassandra存储的特性信息
    return STORAGE_INFO; // 返回预定义的存储信息常量
  }

  @Override
  public void createVirtualTable( // 创建虚拟表方法
      String namespace, // 命名空间
      String table, // 表名
      String leftSourceNamespace, // 左源命名空间
      String leftSourceTable, // 左源表
      String rightSourceNamespace, // 右源命名空间
      String rightSourceTable, // 右源表
      VirtualTableJoinType joinType, // 连接类型
      Map<String, String> options) { // 配置选项
    throw new AssertionError("CommonDistributedStorageAdmin should not call this method"); // Cassandra不支持虚拟表，抛出断言错误
  }

  @Override
  public Optional<VirtualTableInfo> getVirtualTableInfo(String namespace, String table) { // 获取虚拟表信息方法
    // Virtual tables are not supported.
    return Optional.empty(); // Cassandra不支持虚拟表，返回空的Optional
  }

  @Override
  public void close() { // 关闭方法：释放CassandraAdmin占用的资源
    clusterManager.close(); // 关闭集群管理器
  }

  /**
   * Return the ScalarDB datatype value that is equivalent to {@link
   * com.datastax.driver.core.DataType}
   *
   * @return ScalarDB datatype that is equivalent {@link com.datastax.driver.core.DataType}
   */
  private DataType fromCassandraDataType( // 从Cassandra数据类型转换为ScalarDB数据类型方法
      com.datastax.driver.core.DataType.Name cassandraDataTypeName) throws ExecutionException { // 参数：Cassandra数据类型名称
    switch (cassandraDataTypeName) { // 根据Cassandra数据类型进行转换
      case INT: // 如果是INT类型
        return DataType.INT; // 返回ScalarDB的INT类型
      case BIGINT: // 如果是BIGINT类型
        return DataType.BIGINT; // 返回ScalarDB的BIGINT类型
      case FLOAT: // 如果是FLOAT类型
        return DataType.FLOAT; // 返回ScalarDB的FLOAT类型
      case DOUBLE: // 如果是DOUBLE类型
        return DataType.DOUBLE; // 返回ScalarDB的DOUBLE类型
      case TEXT: // 如果是TEXT类型
        return DataType.TEXT; // 返回ScalarDB的TEXT类型
      case BOOLEAN: // 如果是BOOLEAN类型
        return DataType.BOOLEAN; // 返回ScalarDB的BOOLEAN类型
      case BLOB: // 如果是BLOB类型
        return DataType.BLOB; // 返回ScalarDB的BLOB类型
      case DATE: // 如果是DATE类型
        return DataType.DATE; // 返回ScalarDB的DATE类型
      case TIME: // 如果是TIME类型
        return DataType.TIME; // 返回ScalarDB的TIME类型
      case TIMESTAMP: // 如果是TIMESTAMP类型
        return DataType.TIMESTAMPTZ; // 返回ScalarDB的TIMESTAMPTZ类型（带时区的时间戳）
      default: // 其他类型
        throw new ExecutionException( // 抛出执行异常
            String.format("%s is not yet supported", cassandraDataTypeName)); // 格式化错误消息
    }
  }

  /**
   * Returns the equivalent {@link com.datastax.driver.core.DataType}
   *
   * @return the equivalent {@link com.datastax.driver.core.DataType} to the ScalarDB data type
   */
  private com.datastax.driver.core.DataType toCassandraDataType(DataType dataType) { // 从ScalarDB数据类型转换为Cassandra数据类型方法
    switch (dataType) { // 根据ScalarDB数据类型进行转换
      case BOOLEAN: // 如果是BOOLEAN类型
        return com.datastax.driver.core.DataType.cboolean(); // 返回Cassandra的boolean类型
      case INT: // 如果是INT类型
        return com.datastax.driver.core.DataType.cint(); // 返回Cassandra的int类型
      case BIGINT: // 如果是BIGINT类型
        return com.datastax.driver.core.DataType.bigint(); // 返回Cassandra的bigint类型
      case FLOAT: // 如果是FLOAT类型
        return com.datastax.driver.core.DataType.cfloat(); // 返回Cassandra的float类型
      case DOUBLE: // 如果是DOUBLE类型
        return com.datastax.driver.core.DataType.cdouble(); // 返回Cassandra的double类型
      case TEXT: // 如果是TEXT类型
        return com.datastax.driver.core.DataType.text(); // 返回Cassandra的text类型
      case BLOB: // 如果是BLOB类型
        return com.datastax.driver.core.DataType.blob(); // 返回Cassandra的blob类型
      case DATE: // 如果是DATE类型
        return com.datastax.driver.core.DataType.date(); // 返回Cassandra的date类型
      case TIME: // 如果是TIME类型
        return com.datastax.driver.core.DataType.time(); // 返回Cassandra的time类型
      case TIMESTAMPTZ: // 如果是TIMESTAMPTZ类型
        return com.datastax.driver.core.DataType.timestamp(); // 返回Cassandra的timestamp类型
      default: // 其他类型
        throw new AssertionError(); // 抛出断言错误，表示不应出现此情况
    }
  }

  public enum CompactionStrategy { // 压缩策略枚举：定义Cassandra支持的压缩策略
    STCS, // SizeTieredCompactionStrategy：大小分层压缩策略
    LCS, // LeveledCompactionStrategy：分级压缩策略
    TWCS // TimeWindowCompactionStrategy：时间窗口压缩策略
  }

  public enum ReplicationStrategy { // 复制策略枚举：定义Cassandra支持的复制策略
    SIMPLE_STRATEGY("SimpleStrategy"), // SimpleStrategy：简单复制策略，适用于单数据中心
    NETWORK_TOPOLOGY_STRATEGY("NetworkTopologyStrategy"); // NetworkTopologyStrategy：网络拓扑策略，适用于多数据中心
    private final String strategyName; // 策略名称字段

    ReplicationStrategy(final String strategyName) { // 构造函数：初始化策略名称
      this.strategyName = strategyName; // 保存策略名称
    }

    public static ReplicationStrategy fromString(String text) { // 从字符串解析复制策略方法
      for (ReplicationStrategy strategy : ReplicationStrategy.values()) { // 遍历所有复制策略枚举值
        if (strategy.strategyName.equalsIgnoreCase(text)) { // 如果策略名称与输入字符串匹配（忽略大小写）
          return strategy; // 返回对应的策略枚举
        }
      }
      throw new IllegalArgumentException( // 如果没有匹配的策略，抛出非法参数异常
          CoreError.CASSANDRA_NETWORK_STRATEGY_NOT_FOUND.buildMessage(text)); // 格式化错误消息
    }

    @Override
    public String toString() { // 转换为字符串方法
      return strategyName; // 返回策略名称
    }
  }

  private String unquoteIfNecessary(String identifier) { // 去除引号方法：如果标识符被双引号包围，则去除引号并将双引号转义符替换为单引号
    if (identifier == null) { // 如果标识符为null
      return null; // 返回null
    }
    if (identifier.length() >= 2 && identifier.startsWith("\"") && identifier.endsWith("\"")) { // 如果标识符以双引号开头和结尾
      return identifier.substring(1, identifier.length() - 1).replace("\"\"", "\""); // 去除首尾引号，并将双引号转义符""替换为单引号"
    }
    return identifier; // 返回原始标识符
  }
}
