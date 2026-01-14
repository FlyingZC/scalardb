package com.scalar.db.storage.cassandra; // CassandraAdmin测试类所在的包路径

import static com.datastax.driver.core.Metadata.quote; // 导入Cassandra元数据引用方法
import static com.datastax.driver.core.Metadata.quoteIfNecessary; // 导入Cassandra条件引用方法
import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库
import static org.assertj.core.api.Assertions.catchThrowable; // 导入AssertJ异常捕获方法
import static org.mockito.ArgumentMatchers.any; // 导入Mockito任意参数匹配器
import static org.mockito.ArgumentMatchers.anyString; // 导入Mockito任意字符串参数匹配器
import static org.mockito.Mockito.mock; // 导入Mockito模拟对象创建方法
import static org.mockito.Mockito.spy; // 导入Mockito间谍对象创建方法
import static org.mockito.Mockito.times; // 导入Mockito验证调用次数方法
import static org.mockito.Mockito.verify; // 导入Mockito验证方法调用
import static org.mockito.Mockito.when; // 导入Mockito方法行为设置

import com.datastax.driver.core.Cluster; // 导入Cassandra集群接口
import com.datastax.driver.core.ColumnMetadata; // 导入Cassandra列元数据接口
import com.datastax.driver.core.KeyspaceMetadata; // 导入Cassandra键空间元数据接口
import com.datastax.driver.core.Metadata; // 导入Cassandra元数据接口
import com.datastax.driver.core.ResultSet; // 导入Cassandra查询结果集接口
import com.datastax.driver.core.Row; // 导入Cassandra数据行接口
import com.datastax.driver.core.Session; // 导入Cassandra会话接口
import com.datastax.driver.core.querybuilder.QueryBuilder; // 导入Cassandra查询构建器
import com.datastax.driver.core.schemabuilder.Create.Options; // 导入Cassandra创建选项
import com.datastax.driver.core.schemabuilder.CreateKeyspace; // 导入Cassandra创建键空间构建器
import com.datastax.driver.core.schemabuilder.KeyspaceOptions; // 导入Cassandra键空间选项
import com.datastax.driver.core.schemabuilder.SchemaBuilder; // 导入Cassandra模式构建器
import com.datastax.driver.core.schemabuilder.SchemaBuilder.Direction; // 导入Cassandra排序方向枚举
import com.datastax.driver.core.schemabuilder.SchemaStatement; // 导入Cassandra模式语句接口
import com.datastax.driver.core.schemabuilder.TableOptions; // 导入Cassandra表选项
import com.google.common.collect.ImmutableList; // 导入Guava不可变列表
import com.google.common.collect.ImmutableMap; // 导入Guava不可变映射
import com.google.common.collect.ImmutableSet; // 导入Guava不可变集合
import com.scalar.db.api.Scan.Ordering.Order; // 导入ScalarDB扫描排序顺序枚举
import com.scalar.db.api.TableMetadata; // 导入ScalarDB表元数据接口
import com.scalar.db.config.DatabaseConfig; // 导入ScalarDB数据库配置类
import com.scalar.db.exception.storage.ExecutionException; // 导入ScalarDB存储执行异常
import com.scalar.db.io.DataType; // 导入ScalarDB数据类型枚举
import com.scalar.db.storage.cassandra.CassandraAdmin.CompactionStrategy; // 导入Cassandra压缩策略枚举
import com.scalar.db.storage.cassandra.CassandraAdmin.ReplicationStrategy; // 导入Cassandra复制策略枚举
import java.util.Arrays; // 导入Java数组工具类
import java.util.Collections; // 导入Java集合工具类
import java.util.HashMap; // 导入Java哈希映射类
import java.util.HashSet; // 导入Java哈希集合类
import java.util.Iterator; // 导入Java迭代器接口
import java.util.LinkedHashMap; // 导入Java链式哈希映射类
import java.util.List; // 导入Java列表接口
import java.util.Map; // 导入Java映射接口
import java.util.Properties; // 导入Java属性类
import java.util.Set; // 导入Java集合接口
import org.assertj.core.api.Assertions; // 导入AssertJ断言工具类
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5每个测试方法前的注解
import org.junit.jupiter.api.Test; // 导入JUnit5测试方法注解
import org.mockito.ArgumentCaptor; // 导入Mockito参数捕获器
import org.mockito.Mock; // 导入Mockito模拟对象注解
import org.mockito.MockitoAnnotations; // 导入Mockito注解初始化类

public class CassandraAdminTest { // CassandraAdmin功能测试类，用于测试Cassandra数据库管理操作的各种场景

  private static final String METADATA_KEYSPACE = "scalardb"; // 定义ScalarDB元数据存储的键空间名称常量

  private CassandraAdmin cassandraAdmin; // 被测试的CassandraAdmin实例
  @Mock private ClusterManager clusterManager; // 模拟的集群管理器，用于管理Cassandra集群连接
  @Mock private Session cassandraSession; // 模拟的Cassandra会话，用于执行CQL语句
  @Mock private Cluster cluster; // 模拟的Cassandra集群对象，用于获取元数据
  @Mock private Metadata metadata; // 模拟的Cassandra元数据对象，用于获取键空间和表信息
  @Mock private KeyspaceMetadata keyspaceMetadata; // 模拟的键空间元数据对象，用于获取表列表

  @BeforeEach // 每个测试方法执行前的初始化方法
  public void setUp() throws Exception { // 测试初始化设置，配置模拟对象和测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解，创建所有@Mock标注的模拟对象
    when(clusterManager.getSession()).thenReturn(cassandraSession); // 设置clusterManager.getSession()返回模拟的cassandraSession
    Properties cassandraConfigProperties = new Properties(); // 创建Cassandra配置属性对象
    cassandraConfigProperties.setProperty(DatabaseConfig.SYSTEM_NAMESPACE_NAME, METADATA_KEYSPACE); // 设置系统命名空间名称为scalardb
    cassandraAdmin =
        new CassandraAdmin(clusterManager, new DatabaseConfig(cassandraConfigProperties)); // 使用模拟的clusterManager和配置创建CassandraAdmin实例
  }

  @Test // 测试方法注解，标记为JUnit测试方法
  public void getTableMetadata_ClusterManagerShouldBeCalledProperly() throws ExecutionException { // 测试获取表元数据时是否正确调用ClusterManager
    // Arrange // 准备阶段：设置测试数据
    String namespace = "sample_ns"; // 定义测试命名空间名称
    String table = "sample_table"; // 定义测试表名称

    // Act // 执行阶段：调用被测试方法
    cassandraAdmin.getTableMetadata(namespace, table); // 调用CassandraAdmin的getTableMetadata方法

    // Assert // 断言阶段：验证方法调用是否符合预期
    verify(clusterManager).getMetadata(namespace, table); // 验证clusterManager.getMetadata方法被正确调用，参数为namespace和table
  }

  @Test // 测试方法注解
  public void createNamespace_UnknownNetworkStrategyOption_ShouldThrowIllegalArgumentException() { // 测试使用未知的网络策略选项创建命名空间时是否抛出IllegalArgumentException
    // Arrange // 准备阶段
    String namespace = "sample_ns"; // 定义测试命名空间名称
    Map<String, String> options = new HashMap<>(); // 创建选项映射
    options.put(CassandraAdmin.REPLICATION_STRATEGY, "xxx_strategy"); // 设置一个未知的复制策略

    // Act // 执行阶段
    // Assert // 断言阶段
    Assertions.assertThatThrownBy(() -> cassandraAdmin.createNamespace(namespace, options)) // 验证调用createNamespace方法时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型为IllegalArgumentException
  }

  @Test // 测试方法注解
  public void createNamespace_UseSimpleStrategy_ShouldExecuteCreateKeyspaceStatement() // 测试使用Simple策略创建命名空间时是否执行正确的Create Keyspace语句
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段
    String namespace = "sample_ns"; // 定义测试命名空间名称
    String replicationFactor = "3"; // 定义复制因子为3
    Map<String, String> options = new HashMap<>(); // 创建选项映射
    options.put(
        CassandraAdmin.REPLICATION_STRATEGY, ReplicationStrategy.SIMPLE_STRATEGY.toString()); // 设置复制策略为SIMPLE_STRATEGY
    options.put(CassandraAdmin.REPLICATION_FACTOR, replicationFactor); // 设置复制因子

    // Act // 执行阶段
    cassandraAdmin.createNamespace(namespace, options); // 调用createNamespace方法创建命名空间

    // Assert // 断言阶段
    Map<String, Object> replicationOptions = new LinkedHashMap<>(); // 创建复制选项映射
    replicationOptions.put("class", ReplicationStrategy.SIMPLE_STRATEGY.toString()); // 设置复制策略类名
    replicationOptions.put("replication_factor", replicationFactor); // 设置复制因子
    KeyspaceOptions query =
        SchemaBuilder.createKeyspace(namespace).with().replication(replicationOptions); // 构建创建键空间的CQL语句
    verify(cassandraSession).execute(query.getQueryString()); // 验证执行了创建键空间的CQL语句
    verifyCreateMetadataKeyspaceQuery(replicationOptions); // 验证创建了元数据键空间
    verifyCreateKeyspacesTableQuery(); // 验证创建了命名空间表
    verifyInsertIntoKeyspacesTableQuery(METADATA_KEYSPACE); // 验证插入了元数据键空间记录
    verifyInsertIntoKeyspacesTableQuery(namespace); // 验证插入了新创建的命名空间记录
  }

  @Test // 测试方法注解
  public void createNamespace_UseNetworkTopologyStrategy_ShouldExecuteCreateKeyspaceStatement() // 测试使用NetworkTopology策略创建命名空间时是否执行正确的Create Keyspace语句
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段
    String namespace = "sample_ns"; // 定义测试命名空间名称
    String replicationFactor = "5"; // 定义复制因子为5

    Map<String, String> options = new HashMap<>(); // 创建选项映射
    options.put(
        CassandraAdmin.REPLICATION_STRATEGY,
        ReplicationStrategy.NETWORK_TOPOLOGY_STRATEGY.toString()); // 设置复制策略为NETWORK_TOPOLOGY_STRATEGY

    options.put(CassandraAdmin.REPLICATION_FACTOR, replicationFactor); // 设置复制因子

    // Act // 执行阶段
    cassandraAdmin.createNamespace(namespace, options); // 调用createNamespace方法创建命名空间

    // Assert // 断言阶段
    Map<String, Object> replicationOptions = new LinkedHashMap<>(); // 创建复制选项映射
    replicationOptions.put("class", ReplicationStrategy.NETWORK_TOPOLOGY_STRATEGY.toString()); // 设置复制策略类名
    replicationOptions.put("dc1", replicationFactor); // 设置数据中心dc1的复制因子
    KeyspaceOptions query =
        SchemaBuilder.createKeyspace(namespace).with().replication(replicationOptions); // 构建创建键空间的CQL语句
    verify(cassandraSession).execute(query.getQueryString()); // 验证执行了创建键空间的CQL语句
    verifyCreateMetadataKeyspaceQuery(replicationOptions); // 验证创建了元数据键空间
    verifyCreateKeyspacesTableQuery(); // 验证创建了命名空间表
    verifyInsertIntoKeyspacesTableQuery(METADATA_KEYSPACE); // 验证插入了元数据键空间记录
    verifyInsertIntoKeyspacesTableQuery(namespace); // 验证插入了新创建的命名空间记录
  }

  @Test // 测试方法注解
  public void
      createNamespace_WithoutReplicationStrategyNorReplicationFactor_ShouldExecuteCreateKeyspaceStatementWithSimpleStrategy() // 测试不指定复制策略和复制因子时是否使用默认的Simple策略创建命名空间
          throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段
    String namespace = "sample_ns"; // 定义测试命名空间名称
    Map<String, String> options = new HashMap<>(); // 创建空的选项映射

    // Act // 执行阶段
    cassandraAdmin.createNamespace(namespace, options); // 调用createNamespace方法创建命名空间

    // Assert // 断言阶段
    Map<String, Object> replicationOptions = new LinkedHashMap<>(); // 创建复制选项映射
    replicationOptions.put("class", ReplicationStrategy.SIMPLE_STRATEGY.toString()); // 设置默认的复制策略为SIMPLE_STRATEGY
    replicationOptions.put("replication_factor", "3"); // 设置默认的复制因子为3
    KeyspaceOptions query =
        SchemaBuilder.createKeyspace(namespace).with().replication(replicationOptions); // 构建创建键空间的CQL语句
    verify(cassandraSession).execute(query.getQueryString()); // 验证执行了创建键空间的CQL语句
    verifyCreateMetadataKeyspaceQuery(replicationOptions); // 验证创建了元数据键空间
    verifyCreateKeyspacesTableQuery(); // 验证创建了命名空间表
    verifyInsertIntoKeyspacesTableQuery(METADATA_KEYSPACE); // 验证插入了元数据键空间记录
    verifyInsertIntoKeyspacesTableQuery(namespace); // 验证插入了新创建的命名空间记录
  }

  @Test // 测试方法注解
  public void createNamespace_WithReservedKeywords_ShouldExecuteCreateKeyspaceStatementProperly() // 测试使用保留关键字作为命名空间名称时是否正确执行Create Keyspace语句
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段
    String namespace = "keyspace"; // 使用Cassandra保留关键字"keyspace"作为命名空间名称
    Map<String, String> options = Collections.emptyMap(); // 创建空的选项映射

    // Act // 执行阶段
    cassandraAdmin.createNamespace(namespace, options); // 调用createNamespace方法创建命名空间

    // Assert // 断言阶段
    Map<String, Object> replicationOptions = new LinkedHashMap<>(); // 创建复制选项映射
    replicationOptions.put("class", ReplicationStrategy.SIMPLE_STRATEGY.toString()); // 设置默认的复制策略为SIMPLE_STRATEGY
    replicationOptions.put("replication_factor", "3"); // 设置默认的复制因子为3
    KeyspaceOptions query =
        SchemaBuilder.createKeyspace(quote(namespace)).with().replication(replicationOptions); // 使用quote方法引用保留关键字，构建创建键空间的CQL语句

    verify(cassandraSession).execute(query.getQueryString()); // 验证执行了创建键空间的CQL语句
    verifyCreateMetadataKeyspaceQuery(replicationOptions); // 验证创建了元数据键空间
    verifyCreateKeyspacesTableQuery(); // 验证创建了命名空间表
    verifyInsertIntoKeyspacesTableQuery(METADATA_KEYSPACE); // 验证插入了元数据键空间记录
    verifyInsertIntoKeyspacesTableQuery(namespace); // 验证插入了新创建的命名空间记录
  }

  private void verifyCreateMetadataKeyspaceQuery(Map<String, Object> replicationOptions) { // 验证创建元数据键空间的CQL语句是否正确执行
    CreateKeyspace query =
        SchemaBuilder.createKeyspace(quoteIfNecessary(METADATA_KEYSPACE)).ifNotExists(); // 构建创建元数据键空间的CQL语句，使用ifNotExists避免重复创建
    String queryString = query.with().replication(replicationOptions).getQueryString(); // 设置复制选项并获取CQL语句字符串
    verify(cassandraSession).execute(queryString); // 验证执行了创建元数据键空间的CQL语句
  }

  private void verifyCreateKeyspacesTableQuery() { // 验证创建命名空间表的CQL语句是否正确执行
    String query =
        SchemaBuilder.createTable(
                quoteIfNecessary(METADATA_KEYSPACE), // 引用元数据键空间名称
                quoteIfNecessary(CassandraAdmin.NAMESPACES_TABLE)) // 引用命名空间表名称
            .addPartitionKey(
                CassandraAdmin.NAMESPACES_NAME_COL, com.datastax.driver.core.DataType.text()) // 添加分区键列，类型为text
            .getQueryString(); // 获取CQL语句字符串
    verify(cassandraSession).execute(query); // 验证执行了创建命名空间表的CQL语句
  }

  private void verifyInsertIntoKeyspacesTableQuery(String keyspace) { // 验证向命名空间表插入记录的CQL语句是否正确执行
    String query =
        QueryBuilder.insertInto(
                quoteIfNecessary(METADATA_KEYSPACE), // 引用元数据键空间名称
                quoteIfNecessary(CassandraAdmin.NAMESPACES_TABLE)) // 引用命名空间表名称
            .value(CassandraAdmin.NAMESPACES_NAME_COL, keyspace) // 设置命名空间名称列的值
            .toString(); // 转换为CQL语句字符串
    verify(cassandraSession).execute(query); // 验证执行了插入命名空间记录的CQL语句
  }

  @Test // 测试方法注解
  public void
      createTableInternal_WithoutSettingCompactionStrategy_ShouldExecuteCreateTableStatementWithStcs() // 测试不设置压缩策略时是否使用默认的STCS策略创建表
          throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段
    String namespace = "sample_ns"; // 定义测试命名空间名称
    String table = "sample_table"; // 定义测试表名称
    TableMetadata tableMetadata =
        TableMetadata.newBuilder() // 开始构建表元数据
            .addPartitionKey("c1") // 添加分区键c1
            .addClusteringKey("c4") // 添加聚类键c4
            .addColumn("c1", DataType.INT) // 添加列c1，类型为INT
            .addColumn("c2", DataType.TEXT) // 添加列c2，类型为TEXT
            .addColumn("c3", DataType.BLOB) // 添加列c3，类型为BLOB
            .addColumn("c4", DataType.BIGINT) // 添加列c4，类型为BIGINT
            .addColumn("c5", DataType.BOOLEAN) // 添加列c5，类型为BOOLEAN
            .addColumn("c6", DataType.DOUBLE) // 添加列c6，类型为DOUBLE
            .addColumn("c7", DataType.FLOAT) // 添加列c7，类型为FLOAT
            .addColumn("c8", DataType.DATE) // 添加列c8，类型为DATE
            .addColumn("c9", DataType.TIME) // 添加列c9，类型为TIME
            .addColumn("c10", DataType.TIMESTAMPTZ) // 添加列c10，类型为TIMESTAMPTZ
            .addSecondaryIndex("c2") // 添加c2列的二级索引
            .addSecondaryIndex("c4") // 添加c4列的二级索引
            .build(); // 构建表元数据对象

    // Act // 执行阶段
    cassandraAdmin.createTableInternal(namespace, table, tableMetadata, false, new HashMap<>()); // 调用createTableInternal方法创建表

    // Assert // 断言阶段
    TableOptions<Options> createTableStatement =
        SchemaBuilder.createTable(namespace, table) // 开始构建创建表的CQL语句
            .addPartitionKey("c1", com.datastax.driver.core.DataType.cint()) // 添加分区键c1，类型为cint
            .addClusteringColumn("c4", com.datastax.driver.core.DataType.bigint()) // 添加聚类列c4，类型为bigint
            .addColumn("c2", com.datastax.driver.core.DataType.text()) // 添加列c2，类型为text
            .addColumn("c3", com.datastax.driver.core.DataType.blob()) // 添加列c3，类型为blob
            .addColumn("c5", com.datastax.driver.core.DataType.cboolean()) // 添加列c5，类型为cboolean
            .addColumn("c6", com.datastax.driver.core.DataType.cdouble()) // 添加列c6，类型为cdouble
            .addColumn("c7", com.datastax.driver.core.DataType.cfloat()) // 添加列c7，类型为cfloat
            .addColumn("c8", com.datastax.driver.core.DataType.date()) // 添加列c8，类型为date
            .addColumn("c9", com.datastax.driver.core.DataType.time()) // 添加列c9，类型为time
            .addColumn("c10", com.datastax.driver.core.DataType.timestamp()) // 添加列c10，类型为timestamp
            .withOptions() // 开始设置表选项
            .clusteringOrder("c4", Direction.ASC) // 设置聚类键c4的排序为升序
            .compactionOptions(SchemaBuilder.sizedTieredStategy()); // 设置压缩策略为STCS（Size-Tiered Compaction Strategy）
    verify(cassandraSession).execute(createTableStatement.getQueryString()); // 验证执行了创建表的CQL语句
  }

  @Test // 测试方法注解
  public void
      createTableInternal_WithLcsCompaction_ShouldExecuteCreateTableStatementWithLcsCompaction() // 测试使用LCS压缩策略创建表时是否执行正确的Create Table语句
          throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段
    String namespace = "sample_ns"; // 定义测试命名空间名称
    String table = "sample_table"; // 定义测试表名称
    TableMetadata tableMetadata =
        TableMetadata.newBuilder() // 开始构建表元数据
            .addPartitionKey("c1") // 添加分区键c1
            .addPartitionKey("c7") // 添加分区键c7
            .addClusteringKey("c4") // 添加聚类键c4
            .addClusteringKey("c6", Order.DESC) // 添加聚类键c6，排序为降序
            .addClusteringKey("c9", Order.ASC) // 添加聚类键c9，排序为升序
            .addColumn("c1", DataType.INT) // 添加列c1，类型为INT
            .addColumn("c2", DataType.TEXT) // 添加列c2，类型为TEXT
            .addColumn("c3", DataType.BLOB) // 添加列c3，类型为BLOB
            .addColumn("c4", DataType.DOUBLE) // 添加列c4，类型为DOUBLE
            .addColumn("c5", DataType.BIGINT) // 添加列c5，类型为BIGINT
            .addColumn("c6", DataType.BOOLEAN) // 添加列c6，类型为BOOLEAN
            .addColumn("c7", DataType.TEXT) // 添加列c7，类型为TEXT
            .addColumn("c8", DataType.DATE) // 添加列c8，类型为DATE
            .addColumn("c9", DataType.TIME) // 添加列c9，类型为TIME
            .addColumn("c10", DataType.TIMESTAMPTZ) // 添加列c10，类型为TIMESTAMPTZ
            .addSecondaryIndex("c2") // 添加c2列的二级索引
            .addSecondaryIndex("c4") // 添加c4列的二级索引
            .build(); // 构建表元数据对象
    HashMap<String, String> options = new HashMap<>(); // 创建选项映射
    options.put(CassandraAdmin.COMPACTION_STRATEGY, CompactionStrategy.LCS.toString()); // 设置压缩策略为LCS（Leveled Compaction Strategy）

    // Act // 执行阶段
    cassandraAdmin.createTableInternal(namespace, table, tableMetadata, false, options); // 调用createTableInternal方法创建表

    // Assert // 断言阶段
    TableOptions<Options> createTableStatement =
        SchemaBuilder.createTable(namespace, table) // 开始构建创建表的CQL语句
            .addPartitionKey("c1", com.datastax.driver.core.DataType.cint()) // 添加分区键c1，类型为cint
            .addPartitionKey("c7", com.datastax.driver.core.DataType.text()) // 添加分区键c7，类型为text
            .addClusteringColumn("c4", com.datastax.driver.core.DataType.cdouble()) // 添加聚类列c4，类型为cdouble
            .addClusteringColumn("c6", com.datastax.driver.core.DataType.cboolean()) // 添加聚类列c6，类型为cboolean
            .addClusteringColumn("c9", com.datastax.driver.core.DataType.time()) // 添加聚类列c9，类型为time
            .addColumn("c2", com.datastax.driver.core.DataType.text()) // 添加列c2，类型为text
            .addColumn("c3", com.datastax.driver.core.DataType.blob()) // 添加列c3，类型为blob
            .addColumn("c5", com.datastax.driver.core.DataType.bigint()) // 添加列c5，类型为bigint
            .addColumn("c8", com.datastax.driver.core.DataType.date()) // 添加列c8，类型为date
            .addColumn("c10", com.datastax.driver.core.DataType.timestamp()) // 添加列c10，类型为timestamp
            .withOptions() // 开始设置表选项
            .clusteringOrder("c4", Direction.ASC) // 设置聚类键c4的排序为升序
            .clusteringOrder("c6", Direction.DESC) // 设置聚类键c6的排序为降序
            .clusteringOrder("c9", Direction.ASC) // 设置聚类键c9的排序为升序
            .compactionOptions(SchemaBuilder.leveledStrategy()); // 设置压缩策略为LCS（Leveled Compaction Strategy）
    verify(cassandraSession).execute(createTableStatement.getQueryString()); // 验证执行了创建表的CQL语句
  }

  @Test // 测试方法注解
  public void createTableInternal_ReservedKeywords_ShouldExecuteCreateTableStatementProperly() // 测试使用保留关键字作为表名和列名时是否正确执行Create Table语句
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段
    String namespace = "keyspace"; // 使用Cassandra保留关键字"keyspace"作为命名空间名称
    String table = "table"; // 使用Cassandra保留关键字"table"作为表名称
    TableMetadata tableMetadata =
        TableMetadata.newBuilder() // 开始构建表元数据
            .addPartitionKey("from") // 添加分区键from（保留关键字）
            .addPartitionKey("c7") // 添加分区键c7
            .addClusteringKey("two") // 添加聚类键two（保留关键字）
            .addClusteringKey("c6", Order.DESC) // 添加聚类键c6，排序为降序
            .addColumn("from", DataType.INT) // 添加列from（保留关键字），类型为INT
            .addColumn("to", DataType.TEXT) // 添加列to（保留关键字），类型为TEXT
            .addColumn("one", DataType.BLOB) // 添加列one（保留关键字），类型为BLOB
            .addColumn("two", DataType.DOUBLE) // 添加列two（保留关键字），类型为DOUBLE
            .addColumn("password", DataType.BIGINT) // 添加列password（保留关键字），类型为BIGINT
            .addColumn("c6", DataType.BOOLEAN) // 添加列c6，类型为BOOLEAN
            .addColumn("c7", DataType.TEXT) // 添加列c7，类型为TEXT
            .addSecondaryIndex("to") // 添加to列的二级索引
            .addSecondaryIndex("two") // 添加two列的二级索引
            .build(); // 构建表元数据对象
    HashMap<String, String> options = new HashMap<>(); // 创建选项映射
    options.put(CassandraAdmin.COMPACTION_STRATEGY, CompactionStrategy.LCS.toString()); // 设置压缩策略为LCS

    // Act // 执行阶段
    cassandraAdmin.createTableInternal(namespace, table, tableMetadata, false, options); // 调用createTableInternal方法创建表

    // Assert // 断言阶段
    TableOptions<Options> createTableStatement =
        SchemaBuilder.createTable(quote(namespace), quote(table)) // 使用quote方法引用保留关键字，开始构建创建表的CQL语句
            .addPartitionKey("\"from\"", com.datastax.driver.core.DataType.cint()) // 添加分区键from，使用双引号引用，类型为cint
            .addPartitionKey("c7", com.datastax.driver.core.DataType.text()) // 添加分区键c7，类型为text
            .addClusteringColumn("\"two\"", com.datastax.driver.core.DataType.cdouble()) // 添加聚类列two，使用双引号引用，类型为cdouble
            .addClusteringColumn("c6", com.datastax.driver.core.DataType.cboolean()) // 添加聚类列c6，类型为cboolean
            .addColumn("\"to\"", com.datastax.driver.core.DataType.text()) // 添加列to，使用双引号引用，类型为text
            .addColumn("\"one\"", com.datastax.driver.core.DataType.blob()) // 添加列one，使用双引号引用，类型为blob
            .addColumn("\"password\"", com.datastax.driver.core.DataType.bigint()) // 添加列password，使用双引号引用，类型为bigint
            .withOptions() // 开始设置表选项
            .clusteringOrder("\"two\"", Direction.ASC) // 设置聚类键two的排序为升序
            .clusteringOrder("c6", Direction.DESC) // 设置聚类键c6的排序为降序
            .compactionOptions(SchemaBuilder.leveledStrategy()); // 设置压缩策略为LCS
    verify(cassandraSession).execute(createTableStatement.getQueryString()); // 验证执行了创建表的CQL语句
  }

  @Test // 测试方法注解
  public void createSecondaryIndex_WithTwoIndexesNames_ShouldCreateBothIndexes() // 测试创建两个二级索引时是否正确执行Create Index语句
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段
    String namespace = "sample_ns"; // 定义测试命名空间名称
    String table = "sample_table"; // 定义测试表名称
    Set<String> indexes = new HashSet<>(); // 创建索引名称集合
    indexes.add("c1"); // 添加列c1的索引
    indexes.add("c5"); // 添加列c5的索引

    // Act // 执行阶段
    cassandraAdmin.createSecondaryIndexes(namespace, table, indexes, false); // 调用createSecondaryIndexes方法创建二级索引

    // Assert // 断言阶段
    SchemaStatement c1IndexStatement =
        SchemaBuilder.createIndex(table + "_" + CassandraAdmin.INDEX_NAME_PREFIX + "_c1") // 构建c1列的索引名称
            .onTable(namespace, table) // 指定索引所在的表
            .andColumn("c1"); // 指定索引的列
    SchemaStatement c5IndexStatement =
        SchemaBuilder.createIndex(table + "_" + CassandraAdmin.INDEX_NAME_PREFIX + "_c5") // 构建c5列的索引名称
            .onTable(namespace, table) // 指定索引所在的表
            .andColumn("c5"); // 指定索引的列
    verify(cassandraSession).execute(c1IndexStatement.getQueryString()); // 验证执行了创建c1索引的CQL语句
    verify(cassandraSession).execute(c5IndexStatement.getQueryString()); // 验证执行了创建c5索引的CQL语句
  }

  @Test // 测试方法注解
  public void createSecondaryIndex_WithReservedKeywordsIndexesNames_ShouldCreateBothIndexes() // 测试使用保留关键字作为索引列名时是否正确创建两个二级索引
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段
    String namespace = "sample_ns"; // 定义测试命名空间名称
    String table = "sample_table"; // 定义测试表名称
    Set<String> indexes = new HashSet<>(); // 创建索引名称集合
    indexes.add("from"); // 添加列from（保留关键字）的索引
    indexes.add("to"); // 添加列to（保留关键字）的索引

    // Act // 执行阶段
    cassandraAdmin.createSecondaryIndexes(namespace, table, indexes, false); // 调用createSecondaryIndexes方法创建二级索引

    // Assert // 断言阶段
    SchemaStatement c1IndexStatement =
        SchemaBuilder.createIndex(table + "_" + CassandraAdmin.INDEX_NAME_PREFIX + "_from") // 构建from列的索引名称
            .onTable(namespace, table) // 指定索引所在的表
            .andColumn("\"from\""); // 指定索引的列，使用双引号引用保留关键字
    SchemaStatement c2IndexStatement =
        SchemaBuilder.createIndex(table + "_" + CassandraAdmin.INDEX_NAME_PREFIX + "_to") // 构建to列的索引名称
            .onTable(namespace, table) // 指定索引所在的表
            .andColumn("\"to\""); // 指定索引的列，使用双引号引用保留关键字
    verify(cassandraSession).execute(c1IndexStatement.getQueryString()); // 验证执行了创建from索引的CQL语句
    verify(cassandraSession).execute(c2IndexStatement.getQueryString()); // 验证执行了创建to索引的CQL语句
  }

  @Test // 测试方法注解
  public void dropTable_WithCorrectParameters_ShouldDropTable() throws ExecutionException { // 测试使用正确参数删除表时是否执行正确的Drop Table语句
    // Arrange // 准备阶段
    String namespace = "sample_ns"; // 定义测试命名空间名称
    String table = "sample_table"; // 定义测试表名称

    ResultSet selectQueryResult = mock(ResultSet.class); // 模拟查询结果集
    Row row1 = mock(Row.class); // 模拟第一行数据
    when(row1.getString("name")).thenReturn(METADATA_KEYSPACE); // 设置第一行的name字段值为元数据键空间名称
    Row row2 = mock(Row.class); // 模拟第二行数据
    when(row2.getString("name")).thenReturn(namespace); // 设置第二行的name字段值为测试命名空间名称
    when(selectQueryResult.all()).thenReturn(Arrays.asList(row1, row2)); // 设置查询结果返回两行数据
    when(cassandraSession.execute(anyString())).thenReturn(null, selectQueryResult); // 设置execute方法第一次返回null，第二次返回查询结果

    // Act // 执行阶段
    cassandraAdmin.dropTable(namespace, table); // 调用dropTable方法删除表

    // Assert // 断言阶段
    String dropTableStatement = SchemaBuilder.dropTable(namespace, table).getQueryString(); // 构建删除表的CQL语句
    verify(cassandraSession).execute(dropTableStatement); // 验证执行了删除表的CQL语句
    verifySelectTwoFromKeyspacesTableQuery(); // 验证执行了查询命名空间表的语句
  }

  @Test // 测试方法注解
  public void dropTable_WithReservedKeywords_ShouldDropTable() throws ExecutionException { // 测试使用保留关键字作为表名和命名空间名时是否正确删除表
    // Arrange // 准备阶段
    String namespace = "keyspace"; // 使用Cassandra保留关键字"keyspace"作为命名空间名称
    String table = "table"; // 使用Cassandra保留关键字"table"作为表名称

    ResultSet selectQueryResult = mock(ResultSet.class); // 模拟查询结果集
    Row row1 = mock(Row.class); // 模拟第一行数据
    when(row1.getString("name")).thenReturn(METADATA_KEYSPACE); // 设置第一行的name字段值为元数据键空间名称
    Row row2 = mock(Row.class); // 模拟第二行数据
    when(row2.getString("name")).thenReturn(namespace); // 设置第二行的name字段值为测试命名空间名称
    when(selectQueryResult.all()).thenReturn(Arrays.asList(row1, row2)); // 设置查询结果返回两行数据
    when(cassandraSession.execute(anyString())).thenReturn(null, selectQueryResult); // 设置execute方法第一次返回null，第二次返回查询结果

    // Act // 执行阶段
    cassandraAdmin.dropTable(namespace, table); // 调用dropTable方法删除表

    // Assert // 断言阶段
    String dropTableStatement =
        SchemaBuilder.dropTable(quote(namespace), quote(table)).getQueryString(); // 使用quote方法引用保留关键字，构建删除表的CQL语句
    verify(cassandraSession).execute(dropTableStatement); // 验证执行了删除表的CQL语句
    verifySelectTwoFromKeyspacesTableQuery(); // 验证执行了查询命名空间表的语句
  }

  @Test // 测试方法注解
  public void
      dropNamespace_WithCorrectParametersWithOnlyMetadataKeyspacesLeft_ShouldDropKeyspaceAndMetadataKeyspace() // 测试删除命名空间后只剩元数据键空间时，是否同时删除元数据键空间
          throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段
    String namespace = "sample_ns"; // 定义测试命名空间名称
    ResultSet selectQueryResult = mock(ResultSet.class); // 模拟查询结果集
    Row row = mock(Row.class); // 模拟行数据
    when(row.getString("name")).thenReturn(METADATA_KEYSPACE); // 设置行的name字段值为元数据键空间名称
    when(selectQueryResult.all()).thenReturn(Collections.singletonList(row)); // 设置查询结果只返回一行数据（元数据键空间）
    when(cassandraSession.execute(anyString())).thenReturn(null, null, selectQueryResult, null); // 设置execute方法返回多个结果

    com.datastax.driver.core.TableMetadata tableMetadata =
        mock(com.datastax.driver.core.TableMetadata.class); // 模拟表元数据
    when(tableMetadata.getName()).thenReturn(CassandraAdmin.NAMESPACES_TABLE); // 设置表名为命名空间表

    when(cassandraSession.getCluster()).thenReturn(cluster); // 设置getCluster方法返回模拟的cluster
    when(cluster.getMetadata()).thenReturn(metadata); // 设置getMetadata方法返回模拟的metadata
    when(metadata.getKeyspace(any())).thenReturn(keyspaceMetadata); // 设置getKeyspace方法返回模拟的keyspaceMetadata
    when(keyspaceMetadata.getTables()).thenReturn(Collections.singletonList(tableMetadata)); // 设置getTables方法返回包含命名空间表的列表

    // Act // 执行阶段
    cassandraAdmin.dropNamespace(namespace); // 调用dropNamespace方法删除命名空间

    // Assert // 断言阶段
    String dropKeyspaceStatement = SchemaBuilder.dropKeyspace(namespace).getQueryString(); // 构建删除键空间的CQL语句
    verify(cassandraSession).execute(dropKeyspaceStatement); // 验证执行了删除键空间的CQL语句
    verifyDeleteFromKeyspacesTableQuery(namespace); // 验证执行了从命名空间表删除记录的语句
    verifySelectTwoFromKeyspacesTableQuery(); // 验证执行了查询命名空间表的语句
    verifyGetTablesInMetadataKeyspace(); // 验证执行了获取元数据键空间中表的语句
    verifyDropMetadataKeyspaceQuery(); // 验证执行了删除元数据键空间的语句
  }

  @Test // 测试方法注解
  public void dropNamespace_WithCorrectParametersWithSomeKeyspacesLeft_ShouldOnlyDropKeyspace() // 测试删除命名空间后还有其他命名空间时，是否只删除该命名空间
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段
    String namespace = "sample_ns"; // 定义测试命名空间名称
    ResultSet selectQueryResult = mock(ResultSet.class); // 模拟查询结果集
    when(selectQueryResult.all()).thenReturn(Arrays.asList(mock(Row.class), mock(Row.class))); // 设置查询结果返回两行数据（表示还有其他命名空间）
    when(cassandraSession.execute(anyString())).thenReturn(null, null, selectQueryResult, null); // 设置execute方法返回多个结果

    // Act // 执行阶段
    cassandraAdmin.dropNamespace(namespace); // 调用dropNamespace方法删除命名空间

    // Assert // 断言阶段
    String dropKeyspaceStatement = SchemaBuilder.dropKeyspace(namespace).getQueryString(); // 构建删除键空间的CQL语句
    verify(cassandraSession).execute(dropKeyspaceStatement); // 验证执行了删除键空间的CQL语句
    verifyDeleteFromKeyspacesTableQuery(namespace); // 验证执行了从命名空间表删除记录的语句
    verifySelectTwoFromKeyspacesTableQuery(); // 验证执行了查询命名空间表的语句
  }

  @Test // 测试方法注解
  public void dropNamespace_WithReservedKeywordNamespace_ShouldDropKeyspace() // 测试使用保留关键字作为命名空间名时是否正确删除命名空间
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段
    String namespace = "keyspace"; // 使用Cassandra保留关键字"keyspace"作为命名空间名称
    ResultSet selectQueryResult = mock(ResultSet.class); // 模拟查询结果集
    Row row = mock(Row.class); // 模拟行数据
    when(row.getString("name")).thenReturn(METADATA_KEYSPACE); // 设置行的name字段值为元数据键空间名称
    when(selectQueryResult.all()).thenReturn(Collections.singletonList(row)); // 设置查询结果只返回一行数据
    when(cassandraSession.execute(anyString())).thenReturn(null, null, selectQueryResult, null); // 设置execute方法返回多个结果

    com.datastax.driver.core.TableMetadata tableMetadata =
        mock(com.datastax.driver.core.TableMetadata.class); // 模拟表元数据
    when(tableMetadata.getName()).thenReturn(CassandraAdmin.NAMESPACES_TABLE); // 设置表名为命名空间表

    when(cassandraSession.getCluster()).thenReturn(cluster); // 设置getCluster方法返回模拟的cluster
    when(cluster.getMetadata()).thenReturn(metadata); // 设置getMetadata方法返回模拟的metadata
    when(metadata.getKeyspace(any())).thenReturn(keyspaceMetadata); // 设置getKeyspace方法返回模拟的keyspaceMetadata
    when(keyspaceMetadata.getTables()).thenReturn(Collections.singletonList(tableMetadata)); // 设置getTables方法返回包含命名空间表的列表

    // Act // 执行阶段
    cassandraAdmin.dropNamespace(namespace); // 调用dropNamespace方法删除命名空间

    // Assert // 断言阶段
    String dropKeyspaceStatement = SchemaBuilder.dropKeyspace(quote(namespace)).getQueryString(); // 使用quote方法引用保留关键字，构建删除键空间的CQL语句
    verify(cassandraSession).execute(dropKeyspaceStatement); // 验证执行了删除键空间的CQL语句
    verifyDeleteFromKeyspacesTableQuery(namespace); // 验证执行了从命名空间表删除记录的语句
    verifySelectTwoFromKeyspacesTableQuery(); // 验证执行了查询命名空间表的语句
    verifyGetTablesInMetadataKeyspace(); // 验证执行了获取元数据键空间中表的语句
    verifyDropMetadataKeyspaceQuery(); // 验证执行了删除元数据键空间的语句
  }

  private void verifyDeleteFromKeyspacesTableQuery(String keyspace) { // 验证从命名空间表删除记录的CQL语句是否正确执行
    String query =
        QueryBuilder.delete() // 开始构建删除语句
            .from(
                quoteIfNecessary(METADATA_KEYSPACE), // 引用元数据键空间名称
                quoteIfNecessary(CassandraAdmin.NAMESPACES_TABLE)) // 引用命名空间表名称
            .where(QueryBuilder.eq(CassandraAdmin.NAMESPACES_NAME_COL, keyspace)) // 设置删除条件：name列等于指定的键空间名称
            .toString(); // 转换为CQL语句字符串
    verify(cassandraSession).execute(query); // 验证执行了从命名空间表删除记录的CQL语句
  }

  private void verifySelectTwoFromKeyspacesTableQuery() { // 验证从命名空间表查询两条记录的CQL语句是否正确执行
    String query =
        QueryBuilder.select(CassandraAdmin.NAMESPACES_NAME_COL) // 选择name列
            .from(
                quoteIfNecessary(METADATA_KEYSPACE), // 引用元数据键空间名称
                quoteIfNecessary(CassandraAdmin.NAMESPACES_TABLE)) // 引用命名空间表名称
            .limit(2) // 限制查询结果为两条记录
            .getQueryString(); // 获取CQL语句字符串
    verify(cassandraSession).execute(query); // 验证执行了查询命名空间表的CQL语句
  }

  private void verifyGetTablesInMetadataKeyspace() { // 验证获取元数据键空间中表的方法调用链
    verify(cassandraSession).getCluster(); // 验证调用了getCluster方法
    verify(cluster).getMetadata(); // 验证调用了getMetadata方法
    verify(metadata).getKeyspace(METADATA_KEYSPACE); // 验证调用了getKeyspace方法获取元数据键空间
    verify(keyspaceMetadata).getTables(); // 验证调用了getTables方法获取表列表
  }

  private void verifyDropMetadataKeyspaceQuery() { // 验证删除元数据键空间的CQL语句是否正确执行
    String query = SchemaBuilder.dropKeyspace(quoteIfNecessary(METADATA_KEYSPACE)).getQueryString(); // 使用quoteIfNecessary引用元数据键空间名称，构建删除键空间的CQL语句
    verify(cassandraSession).execute(query); // 验证执行了删除元数据键空间的CQL语句
  }

  @Test // 测试方法注解
  public void getNamespaceTableNames_ShouldReturnTableNames() throws ExecutionException { // 测试获取命名空间中的表名列表是否正确返回
    // Arrange // 准备阶段
    String namespace = "sample_ns"; // 定义测试命名空间名称
    List<String> expectedTableNames = ImmutableList.of("t1", "t2"); // 定义期望的表名列表
    com.datastax.driver.core.TableMetadata tableMetadata1 =
        mock(com.datastax.driver.core.TableMetadata.class); // 模拟第一个表元数据
    when(tableMetadata1.getName()).thenReturn("t1"); // 设置第一个表的名称为t1
    com.datastax.driver.core.TableMetadata tableMetadata2 =
        mock(com.datastax.driver.core.TableMetadata.class); // 模拟第二个表元数据
    when(tableMetadata2.getName()).thenReturn("t2"); // 设置第二个表的名称为t2
    List<com.datastax.driver.core.TableMetadata> tableMetadataList =
        ImmutableList.of(tableMetadata1, tableMetadata2); // 创建表元数据列表

    when(cassandraSession.getCluster()).thenReturn(cluster); // 设置getCluster方法返回模拟的cluster
    when(cluster.getMetadata()).thenReturn(metadata); // 设置getMetadata方法返回模拟的metadata
    when(metadata.getKeyspace(any())).thenReturn(keyspaceMetadata); // 设置getKeyspace方法返回模拟的keyspaceMetadata
    when(keyspaceMetadata.getTables()).thenReturn(tableMetadataList); // 设置getTables方法返回表元数据列表

    // Act // 执行阶段
    Set<String> actualTableNames = cassandraAdmin.getNamespaceTableNames(namespace); // 调用getNamespaceTableNames方法获取表名集合

    // Assert // 断言阶段
    assertThat(actualTableNames).isEqualTo(ImmutableSet.copyOf(expectedTableNames)); // 验证返回的表名集合与期望值相等
  }

  @Test // 测试方法注解
  public void truncateTable_WithCorrectParameters_ShouldTruncateTable() throws ExecutionException { // 测试使用正确参数清空表时是否执行正确的Truncate Table语句
    // Arrange // 准备阶段
    String namespace = "sample_ns"; // 定义测试命名空间名称
    String table = "sample_table"; // 定义测试表名称

    // Act // 执行阶段
    cassandraAdmin.truncateTable(namespace, table); // 调用truncateTable方法清空表

    // Assert // 断言阶段
    String truncateTableStatement = QueryBuilder.truncate(namespace, table).getQueryString(); // 构建清空表的CQL语句
    verify(cassandraSession).execute(truncateTableStatement); // 验证执行了清空表的CQL语句
  }

  @Test // 测试方法注解
  public void truncateTable_WithReservedKeywordsParameters_ShouldTruncateTable() // 测试使用保留关键字作为表名和命名空间名时是否正确清空表
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段
    String namespace = "keyspace"; // 使用Cassandra保留关键字"keyspace"作为命名空间名称
    String table = "table"; // 使用Cassandra保留关键字"table"作为表名称

    // Act // 执行阶段
    cassandraAdmin.truncateTable(namespace, table); // 调用truncateTable方法清空表

    // Assert // 断言阶段
    String truncateTableStatement =
        QueryBuilder.truncate(quote(namespace), quote(table)).getQueryString(); // 使用quote方法引用保留关键字，构建清空表的CQL语句
    verify(cassandraSession).execute(truncateTableStatement); // 验证执行了清空表的CQL语句
  }

  @Test // 测试方法注解
  public void namespaceExists_WithExistingNamespace_ShouldReturnTrue() throws ExecutionException { // 测试检查存在的命名空间时是否返回true
    // Arrange // 准备阶段
    String namespace = "sample_ns"; // 定义测试命名空间名称
    when(clusterManager.getMetadata(anyString(), anyString())) // 设置getMetadata方法返回模拟的表元数据
        .thenReturn(mock(com.datastax.driver.core.TableMetadata.class));
    ResultSet resultSet = mock(ResultSet.class); // 模拟查询结果集
    when(cassandraSession.execute(anyString())).thenReturn(resultSet); // 设置execute方法返回查询结果集
    when(resultSet.one()).thenReturn(mock(Row.class)); // 设置one方法返回模拟的行数据（表示命名空间存在）

    // Act // 执行阶段
    // Assert // 断言阶段
    assertThat(cassandraAdmin.namespaceExists(namespace)).isTrue(); // 验证namespaceExists方法返回true

    verify(clusterManager).getMetadata(METADATA_KEYSPACE, CassandraAdmin.NAMESPACES_TABLE); // 验证调用了getMetadata方法获取命名空间表元数据
    String query =
        QueryBuilder.select(CassandraAdmin.NAMESPACES_NAME_COL) // 选择name列
            .from(
                quoteIfNecessary(METADATA_KEYSPACE), // 引用元数据键空间名称
                quoteIfNecessary(CassandraAdmin.NAMESPACES_TABLE)) // 引用命名空间表名称
            .where(QueryBuilder.eq(CassandraAdmin.NAMESPACES_NAME_COL, quoteIfNecessary(namespace))) // 设置查询条件：name列等于指定的命名空间名称
            .toString(); // 转换为CQL语句字符串
    verify(cassandraSession).execute(query); // 验证执行了查询命名空间的CQL语句
  }

  @Test // 测试方法注解
  public void namespaceExists_WithNonExistingNamespace_ShouldReturnFalse() // 测试检查不存在的命名空间时是否返回false
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段
    String namespace = "sample_ns"; // 定义测试命名空间名称
    when(clusterManager.getMetadata(anyString(), anyString())) // 设置getMetadata方法返回模拟的表元数据
        .thenReturn(mock(com.datastax.driver.core.TableMetadata.class));
    ResultSet resultSet = mock(ResultSet.class); // 模拟查询结果集
    when(cassandraSession.execute(anyString())).thenReturn(resultSet); // 设置execute方法返回查询结果集
    when(resultSet.one()).thenReturn(null); // 设置one方法返回null（表示命名空间不存在）

    // Act // 执行阶段
    // Assert // 断言阶段
    assertThat(cassandraAdmin.namespaceExists(namespace)).isFalse(); // 验证namespaceExists方法返回false

    verify(clusterManager).getMetadata(METADATA_KEYSPACE, CassandraAdmin.NAMESPACES_TABLE); // 验证调用了getMetadata方法获取命名空间表元数据
    String query =
        QueryBuilder.select(CassandraAdmin.NAMESPACES_NAME_COL) // 选择name列
            .from(
                quoteIfNecessary(METADATA_KEYSPACE), // 引用元数据键空间名称
                quoteIfNecessary(CassandraAdmin.NAMESPACES_TABLE)) // 引用命名空间表名称
            .where(QueryBuilder.eq(CassandraAdmin.NAMESPACES_NAME_COL, quoteIfNecessary(namespace))) // 设置查询条件：name列等于指定的命名空间名称
            .toString(); // 转换为CQL语句字符串
    verify(cassandraSession).execute(query); // 验证执行了查询命名空间的CQL语句
  }

  @Test // 测试方法注解
  public void namespaceExists_WithNonExistingKeyspacesTable_ShouldReturnFalse() // 测试命名空间表不存在时是否返回false
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段
    String namespace = "sample_ns"; // 定义测试命名空间名称
    when(clusterManager.getMetadata(anyString(), anyString())).thenReturn(null); // 设置getMetadata方法返回null（表示命名空间表不存在）

    // Act // 执行阶段
    // Assert // 断言阶段
    assertThat(cassandraAdmin.namespaceExists(namespace)).isFalse(); // 验证namespaceExists方法返回false

    verify(clusterManager).getMetadata(METADATA_KEYSPACE, CassandraAdmin.NAMESPACES_TABLE); // 验证调用了getMetadata方法获取命名空间表元数据
  }

  @Test // 测试方法注解

    public void createIndex_ShouldExecuteProperCql() throws ExecutionException { // 测试创建索引时是否执行正确的Create Index CQL语句

      // Arrange // 准备阶段

      String namespace = "sample_ns"; // 定义测试命名空间名称

      String table = "tbl"; // 定义测试表名称

      String columnName = "col"; // 定义测试列名称

  

      // Act // 执行阶段

      cassandraAdmin.createIndex(namespace, table, columnName, Collections.emptyMap()); // 调用createIndex方法创建索引

  

      // Assert // 断言阶段

      ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class); // 创建字符串参数捕获器

      verify(cassandraSession).execute(captor.capture()); // 验证execute方法被调用，并捕获参数

      assertThat(captor.getValue().trim()) // 验证捕获的CQL语句（去除前后空格）

          .isEqualTo("CREATE INDEX tbl_index_col ON sample_ns.tbl(col)"); // 等于期望的创建索引CQL语句

    }

  

    @Test // 测试方法注解

    public void dropIndex_ShouldExecuteProperCql() throws ExecutionException { // 测试删除索引时是否执行正确的Drop Index CQL语句

      // Arrange // 准备阶段

      String namespace = "sample_ns"; // 定义测试命名空间名称

      String table = "tbl"; // 定义测试表名称

      String columnName = "col"; // 定义测试列名称

  

      // Act // 执行阶段

      cassandraAdmin.dropIndex(namespace, table, columnName); // 调用dropIndex方法删除索引

  

  

      // Assert // 断言阶段

      ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class); // 创建字符串参数捕获器

      verify(cassandraSession).execute(captor.capture()); // 验证execute方法被调用，并捕获参数

      assertThat(captor.getValue().trim()).isEqualTo("DROP INDEX sample_ns.tbl_index_col"); // 验证捕获的CQL语句等于期望的删除索引CQL语句

    }

  

    @Test // 测试方法注解

    public void repairTable_ShouldCreateTableAndIndexesIfTheyDoNotExists() throws ExecutionException { // 测试修复表时如果表和索引不存在是否创建它们

      // Arrange // 准备阶段

      String namespace = "sample_ns"; // 定义测试命名空间名称

      String table = "tbl"; // 定义测试表名称

      TableMetadata tableMetadata =

          TableMetadata.newBuilder() // 开始构建表元数据

              .addPartitionKey("c1") // 添加分区键c1

              .addClusteringKey("c4") // 添加聚类键c4

              .addColumn("c1", DataType.INT) // 添加列c1，类型为INT

              .addColumn("c2", DataType.TEXT) // 添加列c2，类型为TEXT

              .addColumn("c3", DataType.BLOB) // 添加列c3，类型为BLOB

              .addColumn("c4", DataType.INT) // 添加列c4，类型为INT

              .addColumn("c5", DataType.BOOLEAN) // 添加列c5，类型为BOOLEAN

              .addSecondaryIndex("c2") // 添加c2列的二级索引

              .addSecondaryIndex("c4") // 添加c4列的二级索引

              .build(); // 构建表元数据对象

      // Act // 执行阶段

      cassandraAdmin.repairTable(namespace, table, tableMetadata, Collections.emptyMap()); // 调用repairTable方法修复表

  

      // Assert table creation // 断言表创建

      TableOptions<Options> createTableStatement =

          SchemaBuilder.createTable(namespace, table) // 开始构建创建表的CQL语句

              .ifNotExists() // 添加ifNotExists子句，避免重复创建

              .addPartitionKey("c1", com.datastax.driver.core.DataType.cint()) // 添加分区键c1，类型为cint

              .addClusteringColumn("c4", com.datastax.driver.core.DataType.cint()) // 添加聚类列c4，类型为cint

              .addColumn("c2", com.datastax.driver.core.DataType.text()) // 添加列c2，类型为text

              .addColumn("c3", com.datastax.driver.core.DataType.blob()) // 添加列c3，类型为blob

              .addColumn("c5", com.datastax.driver.core.DataType.cboolean()) // 添加列c5，类型为cboolean

              .withOptions() // 开始设置表选项

              .clusteringOrder("c4", Direction.ASC) // 设置聚类键c4的排序为升序

              .compactionOptions(SchemaBuilder.sizedTieredStategy()); // 设置压缩策略为STCS

      ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class); // 创建字符串参数捕获器

      verify(cassandraSession, times(3)).execute(captor.capture()); // 验证execute方法被调用3次（创建表和两个索引），并捕获所有参数

      Assertions.assertThat(captor.getAllValues().get(0)) // 验证第一次调用的参数

          .isEqualTo(createTableStatement.getQueryString()); // 等于创建表的CQL语句

      // Assert index creation // 断言索引创建

      Iterator<String> indexIterator = tableMetadata.getSecondaryIndexNames().iterator(); // 获取二级索引名称迭代器

      for (int i = 1; indexIterator.hasNext(); i++) { // 遍历所有二级索引

        String index = indexIterator.next(); // 获取索引名称

        assertThat(captor.getAllValues().get(i).trim()) // 验证第i次调用的参数（去除前后空格）

            .isEqualTo(

                String.format(

                    "CREATE INDEX IF NOT EXISTS tbl_index_%1$s ON sample_ns.tbl(%1$s)", index)); // 等于期望的创建索引CQL语句

      }

    }

  

    @Test // 测试方法注解

    public void repairTable_WhenTableAlreadyExistsWithoutIndex_ShouldCreateIndex() // 测试修复表时如果表已存在但没有索引是否创建索引

        throws ExecutionException { // 可能抛出执行异常

      // Arrange // 准备阶段

      String namespace = "sample_ns"; // 定义测试命名空间名称

      String table = "tbl"; // 定义测试表名称

      TableMetadata tableMetadata =

          TableMetadata.newBuilder() // 开始构建表元数据

              .addPartitionKey("c1") // 添加分区键c1

              .addClusteringKey("c4") // 添加聚类键c4

              .addColumn("c1", DataType.INT) // 添加列c1，类型为INT

              .addColumn("c2", DataType.TEXT) // 添加列c2，类型为TEXT

              .addColumn("c3", DataType.BLOB) // 添加列c3，类型为BLOB

              .addColumn("c4", DataType.INT) // 添加列c4，类型为INT

              .addColumn("c5", DataType.BOOLEAN) // 添加列c5，类型为BOOLEAN

              .addSecondaryIndex("c2") // 添加c2列的二级索引

              .addSecondaryIndex("c4") // 添加c4列的二级索引

              .build(); // 构建表元数据对象

      // The table already exists // 表已存在

      when(clusterManager.getMetadata(namespace, table)) // 设置getMetadata方法返回模拟的表元数据

          .thenReturn(mock(com.datastax.driver.core.TableMetadata.class));

      when(cassandraSession.getCluster()).thenReturn(cluster); // 设置getCluster方法返回模拟的cluster

      when(cluster.getMetadata()).thenReturn(metadata); // 设置getMetadata方法返回模拟的metadata

      when(metadata.getKeyspace(any())).thenReturn(keyspaceMetadata); // 设置getKeyspace方法返回模拟的keyspaceMetadata

      when(keyspaceMetadata.getTable(table)) // 设置getTable方法返回模拟的表元数据

          .thenReturn(mock(com.datastax.driver.core.TableMetadata.class));

  

      CassandraAdmin adminSpy = spy(cassandraAdmin); // 创建CassandraAdmin的间谍对象，用于验证方法调用

  

      // Act // 执行阶段

      adminSpy.repairTable(namespace, table, tableMetadata, Collections.emptyMap()); // 调用repairTable方法修复表

  

      // Assert // 断言阶段

      verify(adminSpy) // 验证adminSpy对象

          .createSecondaryIndexes(namespace, table, tableMetadata.getSecondaryIndexNames(), true); // 调用了createSecondaryIndexes方法创建二级索引，第三个参数为true表示ifNotExists

    }

  @Test // 测试方法注解
  public void addNewColumnToTable_ShouldWorkProperly() throws ExecutionException { // 测试向表添加新列时是否正确执行Alter Table语句
    // Arrange // 准备阶段
    String namespace = "sample_ns"; // 定义测试命名空间名称
    String table = "tbl"; // 定义测试表名称
    String column = "c2"; // 定义测试列名称
    com.datastax.driver.core.TableMetadata tableMetadata =
        mock(com.datastax.driver.core.TableMetadata.class); // 模拟表元数据
    ColumnMetadata c1 = mock(ColumnMetadata.class); // 模拟列元数据
    when(c1.getName()).thenReturn("c1"); // 设置列名称为c1
    when(c1.getType()).thenReturn(com.datastax.driver.core.DataType.text()); // 设置列类型为text
    when(tableMetadata.getPartitionKey()).thenReturn(Collections.singletonList(c1)); // 设置分区键为c1
    when(tableMetadata.getClusteringColumns()).thenReturn(Collections.emptyList()); // 设置聚类列为空列表
    when(tableMetadata.getIndexes()).thenReturn(Collections.emptyList()); // 设置索引为空列表
    when(tableMetadata.getColumns()).thenReturn(Collections.singletonList(c1)); // 设置列为c1
    when(clusterManager.getMetadata(any(), any())).thenReturn(tableMetadata); // 设置getMetadata方法返回表元数据
    when(clusterManager.getSession()).thenReturn(cassandraSession); // 设置getSession方法返回cassandraSession

    // Act // 执行阶段
    cassandraAdmin.addNewColumnToTable(namespace, table, column, DataType.TEXT); // 调用addNewColumnToTable方法添加新列

    // Assert // 断言阶段
    String alterTableQuery =
        SchemaBuilder.alterTable(namespace, table) // 开始构建修改表的CQL语句
            .addColumn(column) // 添加新列
            .type(com.datastax.driver.core.DataType.text()) // 设置列类型为text
            .getQueryString(); // 获取CQL语句字符串
    verify(cassandraSession).execute(alterTableQuery); // 验证执行了添加列的CQL语句
  }

  @Test // 测试方法注解
  public void dropColumnFromTable_ShouldWorkProperly() throws ExecutionException { // 测试从表删除列时是否正确执行Alter Table语句
    // Arrange // 准备阶段
    String namespace = "sample_ns"; // 定义测试命名空间名称
    String table = "tbl"; // 定义测试表名称
    String column = "c2"; // 定义测试列名称
    com.datastax.driver.core.TableMetadata tableMetadata =
        mock(com.datastax.driver.core.TableMetadata.class); // 模拟表元数据
    ColumnMetadata c1 = mock(ColumnMetadata.class); // 模拟列元数据
    when(c1.getName()).thenReturn("c1"); // 设置列名称为c1
    when(c1.getType()).thenReturn(com.datastax.driver.core.DataType.text()); // 设置列类型为text
    when(tableMetadata.getPartitionKey()).thenReturn(Collections.singletonList(c1)); // 设置分区键为c1
    when(tableMetadata.getClusteringColumns()).thenReturn(Collections.emptyList()); // 设置聚类列为空列表
    when(tableMetadata.getIndexes()).thenReturn(Collections.emptyList()); // 设置索引为空列表
    when(tableMetadata.getColumns()).thenReturn(Collections.singletonList(c1)); // 设置列为c1
    when(clusterManager.getMetadata(any(), any())).thenReturn(tableMetadata); // 设置getMetadata方法返回表元数据
    when(clusterManager.getSession()).thenReturn(cassandraSession); // 设置getSession方法返回cassandraSession

    // Act // 执行阶段
    cassandraAdmin.dropColumnFromTable(namespace, table, column); // 调用dropColumnFromTable方法删除列

    // Assert // 断言阶段
    String alterTableQuery =
        SchemaBuilder.alterTable(namespace, table).dropColumn(column).getQueryString(); // 构建删除列的CQL语句
    verify(cassandraSession).execute(alterTableQuery); // 验证执行了删除列的CQL语句
  }

  @Test // 测试方法注解
  public void renameColumn_ShouldWorkProperly() throws ExecutionException { // 测试重命名列时是否正确执行Alter Table语句
    // Arrange // 准备阶段
    String namespace = "sample_ns"; // 定义测试命名空间名称
    String table = "tbl"; // 定义测试表名称
    String oldColumnName = "c1"; // 定义旧列名称
    String newColumnName = "c2"; // 定义新列名称
    com.datastax.driver.core.TableMetadata tableMetadata =
        mock(com.datastax.driver.core.TableMetadata.class); // 模拟表元数据
    ColumnMetadata c1 = mock(ColumnMetadata.class); // 模拟列元数据
    when(c1.getName()).thenReturn(oldColumnName); // 设置列名称为旧列名
    when(c1.getType()).thenReturn(com.datastax.driver.core.DataType.text()); // 设置列类型为text
    when(tableMetadata.getPartitionKey()).thenReturn(Collections.singletonList(c1)); // 设置分区键为c1
    when(tableMetadata.getClusteringColumns()).thenReturn(Collections.emptyList()); // 设置聚类列为空列表
    when(tableMetadata.getIndexes()).thenReturn(Collections.emptyList()); // 设置索引为空列表
    when(tableMetadata.getColumns()).thenReturn(Collections.singletonList(c1)); // 设置列为c1
    when(clusterManager.getMetadata(any(), any())).thenReturn(tableMetadata); // 设置getMetadata方法返回表元数据

    // Act // 执行阶段
    cassandraAdmin.renameColumn(namespace, table, oldColumnName, newColumnName); // 调用renameColumn方法重命名列

    // Assert // 断言阶段
    String alterTableQuery =
        SchemaBuilder.alterTable(namespace, table) // 开始构建修改表的CQL语句
            .renameColumn(oldColumnName) // 指定要重命名的列
            .to(newColumnName) // 指定新的列名称
            .getQueryString(); // 获取CQL语句字符串
    verify(cassandraSession).execute(alterTableQuery); // 验证执行了重命名列的CQL语句
  }

  @Test // 测试方法注解
  public void getNamespacesNames_WithNonExistingKeyspaces_ShouldReturnEmptySet() // 测试命名空间表不存在时是否返回空集合
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段
    when(clusterManager.getMetadata(anyString(), anyString())).thenReturn(null); // 设置getMetadata方法返回null（表示命名空间表不存在）

    // Act // 执行阶段
    Set<String> actualKeyspaceNames = cassandraAdmin.getNamespaceNames(); // 调用getNamespaceNames方法获取命名空间名称集合

    // Assert // 断言阶段
    assertThat(actualKeyspaceNames).isEmpty(); // 验证返回的集合为空
    verify(clusterManager).getMetadata(METADATA_KEYSPACE, CassandraAdmin.NAMESPACES_TABLE); // 验证调用了getMetadata方法获取命名空间表元数据
  }

  @Test // 测试方法注解
  public void getNamespacesNames_WithExistingKeyspaces_ShouldReturnKeyspacesNames() // 测试命名空间表存在时是否正确返回命名空间名称集合
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段
    when(clusterManager.getMetadata(anyString(), anyString())) // 设置getMetadata方法返回模拟的表元数据
        .thenReturn(mock(com.datastax.driver.core.TableMetadata.class));
    ResultSet resultSet = mock(ResultSet.class); // 模拟查询结果集
    Row row1 = mock(Row.class); // 模拟第一行数据
    Row row2 = mock(Row.class); // 模拟第二行数据
    when(row1.getString(CassandraAdmin.NAMESPACES_NAME_COL)).thenReturn("ns1"); // 设置第一行的name字段值为ns1
    when(row2.getString(CassandraAdmin.NAMESPACES_NAME_COL)).thenReturn("ns2"); // 设置第二行的name字段值为ns2
    when(resultSet.all()).thenReturn(Arrays.asList(row1, row2)); // 设置查询结果返回两行数据
    when(cassandraSession.execute(anyString())).thenReturn(resultSet); // 设置execute方法返回查询结果集

    // Act // 执行阶段
    Set<String> actualKeyspaceNames = cassandraAdmin.getNamespaceNames(); // 调用getNamespaceNames方法获取命名空间名称集合

    // Assert // 断言阶段
    assertThat(actualKeyspaceNames).containsOnly("ns1", "ns2"); // 验证返回的集合只包含ns1和ns2
    verify(clusterManager).getMetadata(METADATA_KEYSPACE, CassandraAdmin.NAMESPACES_TABLE); // 验证调用了getMetadata方法获取命名空间表元数据
    String selectQuery =
        QueryBuilder.select(CassandraAdmin.NAMESPACES_NAME_COL) // 选择name列
            .from(
                quoteIfNecessary(METADATA_KEYSPACE), // 引用元数据键空间名称
                quoteIfNecessary(CassandraAdmin.NAMESPACES_TABLE)) // 引用命名空间表名称
            .getQueryString(); // 获取CQL语句字符串
    verify(cassandraSession).execute(selectQuery); // 验证执行了查询命名空间的CQL语句
  }

  @Test // 测试方法注解
  public void unsupportedOperations_ShouldThrowUnsupportedException() { // 测试不支持的操作是否抛出UnsupportedOperationException
    // Arrange // 准备阶段
    String namespace = "sample_ns"; // 定义测试命名空间名称
    String table = "tbl"; // 定义测试表名称
    String column = "col"; // 定义测试列名称

    // Act // 执行阶段
    Throwable thrown1 =
        catchThrowable( // 捕获异常
            () ->
                cassandraAdmin.importTable( // 调用importTable方法（不支持的操作）
                    namespace, table, Collections.emptyMap(), Collections.emptyMap()));
    Throwable thrown2 =
        catchThrowable(() -> cassandraAdmin.renameTable(namespace, table, "new_table")); // 捕获异常，调用renameTable方法（不支持的操作）
    Throwable thrown3 =
        catchThrowable(
            () -> cassandraAdmin.alterColumnType(namespace, table, column, DataType.INT)); // 捕获异常，调用alterColumnType方法（不支持的操作）

    // Assert // 断言阶段
    assertThat(thrown1).isInstanceOf(UnsupportedOperationException.class); // 验证抛出的异常类型为UnsupportedOperationException
    assertThat(thrown2).isInstanceOf(UnsupportedOperationException.class); // 验证抛出的异常类型为UnsupportedOperationException
    assertThat(thrown3).isInstanceOf(UnsupportedOperationException.class); // 验证抛出的异常类型为UnsupportedOperationException
  }

  @Test // 测试方法注解
  public void repairNamespace_WithoutOptions_ShouldCreateNamespaceIfNotExistsAndUpsertMetadata() // 测试不指定选项时修复命名空间是否创建命名空间（如果不存在）并更新元数据
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段
    String namespace = "sample_ns"; // 定义测试命名空间名称

    // Act // 执行阶段
    cassandraAdmin.repairNamespace(namespace, Collections.emptyMap()); // 调用repairNamespace方法修复命名空间

    // Assert // 断言阶段
    Map<String, Object> replicationOptions = new LinkedHashMap<>(); // 创建复制选项映射
    replicationOptions.put("class", ReplicationStrategy.SIMPLE_STRATEGY.toString()); // 设置默认的复制策略为SIMPLE_STRATEGY
    replicationOptions.put("replication_factor", "3"); // 设置默认的复制因子为3
    KeyspaceOptions query =
        SchemaBuilder.createKeyspace(namespace) // 开始构建创建键空间的CQL语句
            .ifNotExists() // 添加ifNotExists子句，避免重复创建
            .with() // 开始设置选项
            .replication(replicationOptions); // 设置复制选项
    verify(cassandraSession).execute(query.getQueryString()); // 验证执行了创建键空间的CQL语句
    verifyCreateMetadataKeyspaceQuery(replicationOptions); // 验证创建了元数据键空间
    verifyCreateKeyspacesTableQuery(); // 验证创建了命名空间表
    verifyInsertIntoKeyspacesTableQuery(METADATA_KEYSPACE); // 验证插入了元数据键空间记录
    verifyInsertIntoKeyspacesTableQuery(namespace); // 验证插入了新创建的命名空间记录
  }

  @Test // 测试方法注解
  public void
      repairNamespace_WithReplicationFactorAndSimpleStategyAsOptions_ShouldCreateNamespaceIfNotExistsAndUpsertMetadata() // 测试指定复制因子和Simple策略时修复命名空间是否创建命名空间（如果不存在）并更新元数据
          throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段
    String namespace = "sample_ns"; // 定义测试命名空间名称
    Map<String, String> options = ImmutableMap.of(CassandraAdmin.REPLICATION_FACTOR, "5"); // 创建选项映射，设置复制因子为5

    // Act // 执行阶段
    cassandraAdmin.repairNamespace(namespace, options); // 调用repairNamespace方法修复命名空间

    // Assert // 断言阶段
    Map<String, Object> replicationOptions = new LinkedHashMap<>(); // 创建复制选项映射
    replicationOptions.put("class", ReplicationStrategy.SIMPLE_STRATEGY.toString()); // 设置复制策略为SIMPLE_STRATEGY
    replicationOptions.put("replication_factor", "5"); // 设置复制因子为5
    KeyspaceOptions query =
        SchemaBuilder.createKeyspace(namespace) // 开始构建创建键空间的CQL语句
            .ifNotExists() // 添加ifNotExists子句，避免重复创建
            .with() // 开始设置选项
            .replication(replicationOptions); // 设置复制选项
    verify(cassandraSession).execute(query.getQueryString()); // 验证执行了创建键空间的CQL语句
    verifyCreateMetadataKeyspaceQuery(replicationOptions); // 验证创建了元数据键空间
    verifyCreateKeyspacesTableQuery(); // 验证创建了命名空间表
    verifyInsertIntoKeyspacesTableQuery(METADATA_KEYSPACE); // 验证插入了元数据键空间记录
    verifyInsertIntoKeyspacesTableQuery(namespace); // 验证插入了新创建的命名空间记录
  }

  @Test // 测试方法注解
  public void
      repairNamespace_WithNetworkTopologyStrategyAsOptions_ShouldCreateNamespaceIfNotExistsAndUpsertMetadata() // 测试指定NetworkTopology策略时修复命名空间是否创建命名空间（如果不存在）并更新元数据
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段
    String namespace = "sample_ns"; // 定义测试命名空间名称
    Map<String, String> options =
        ImmutableMap.of( // 创建选项映射
            CassandraAdmin.REPLICATION_STRATEGY,
            ReplicationStrategy.NETWORK_TOPOLOGY_STRATEGY.toString()); // 设置复制策略为NETWORK_TOPOLOGY_STRATEGY

    // Act // 执行阶段
    cassandraAdmin.repairNamespace(namespace, options); // 调用repairNamespace方法修复命名空间

    // Assert // 断言阶段
    Map<String, Object> replicationOptions = new LinkedHashMap<>(); // 创建复制选项映射
    replicationOptions.put("class", ReplicationStrategy.NETWORK_TOPOLOGY_STRATEGY.toString()); // 设置复制策略为NETWORK_TOPOLOGY_STRATEGY
    replicationOptions.put("dc1", "3"); // 设置数据中心dc1的复制因子为3
    KeyspaceOptions query =
        SchemaBuilder.createKeyspace(namespace) // 开始构建创建键空间的CQL语句
            .ifNotExists() // 添加ifNotExists子句，避免重复创建
            .with() // 开始设置选项
            .replication(replicationOptions); // 设置复制选项
    verify(cassandraSession).execute(query.getQueryString()); // 验证执行了创建键空间的CQL语句
    verifyCreateMetadataKeyspaceQuery(replicationOptions); // 验证创建了元数据键空间
    verifyCreateKeyspacesTableQuery(); // 验证创建了命名空间表
    verifyInsertIntoKeyspacesTableQuery(METADATA_KEYSPACE); // 验证插入了元数据键空间记录
    verifyInsertIntoKeyspacesTableQuery(namespace); // 验证插入了新创建的命名空间记录
  }

  @Test // 测试方法注解
  public void upgrade_withExistingUserKeyspaces_ShouldUpsertKeyspacesIntoNamespacesTable() // 测试升级时如果存在用户键空间是否将它们插入到命名空间表中
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段
    String replicationFactor = "5"; // 定义复制因子为5
    Map<String, String> options = new HashMap<>(); // 创建选项映射
    options.put(
        CassandraAdmin.REPLICATION_STRATEGY, ReplicationStrategy.SIMPLE_STRATEGY.toString()); // 设置复制策略为SIMPLE_STRATEGY
    options.put(CassandraAdmin.REPLICATION_FACTOR, replicationFactor); // 设置复制因子
    Cluster cluster = mock(Cluster.class); // 模拟集群对象
    Metadata metadata = mock(Metadata.class); // 模拟元数据对象
    KeyspaceMetadata keyspace1 = mock(KeyspaceMetadata.class); // 模拟第一个键空间元数据
    KeyspaceMetadata keyspace2 = mock(KeyspaceMetadata.class); // 模拟第二个键空间元数据
    KeyspaceMetadata keyspace3 = mock(KeyspaceMetadata.class); // 模拟第三个键空间元数据
    KeyspaceMetadata keyspace4 = mock(KeyspaceMetadata.class); // 模拟第四个键空间元数据

    when(cassandraSession.getCluster()).thenReturn(cluster); // 设置getCluster方法返回模拟的cluster
    when(cluster.getMetadata()).thenReturn(metadata); // 设置getMetadata方法返回模拟的metadata
    when(metadata.getKeyspaces()) // 设置getKeyspaces方法返回键空间元数据列表
        .thenReturn(ImmutableList.of(keyspace1, keyspace2, keyspace3, keyspace4));
    when(keyspace1.getName()).thenReturn("system_foo"); // 设置第一个键空间名称为system_foo（系统键空间，应被忽略）
    when(keyspace2.getName()).thenReturn(METADATA_KEYSPACE); // 设置第二个键空间名称为元数据键空间
    when(keyspace3.getName()).thenReturn("ks1"); // 设置第三个键空间名称为ks1（用户键空间）
    when(keyspace4.getName()).thenReturn("ks2"); // 设置第四个键空间名称为ks2（用户键空间）

    // Act // 执行阶段
    cassandraAdmin.upgrade(options); // 调用upgrade方法执行升级

    // Assert // 断言阶段
    Map<String, Object> replicationOptions = new LinkedHashMap<>(); // 创建复制选项映射
    replicationOptions.put("class", ReplicationStrategy.SIMPLE_STRATEGY.toString()); // 设置复制策略为SIMPLE_STRATEGY
    replicationOptions.put("replication_factor", replicationFactor); // 设置复制因子
    verifyCreateMetadataKeyspaceQuery(replicationOptions); // 验证创建了元数据键空间
    verifyCreateKeyspacesTableQuery(); // 验证创建了命名空间表
    verifyInsertIntoKeyspacesTableQuery(METADATA_KEYSPACE); // 验证插入了元数据键空间记录
    verify(clusterManager, times(6)).getSession(); // 验证getSession方法被调用6次
    String upsertKs1Query =
        QueryBuilder.insertInto( // 构建插入键空间ks1的CQL语句
                quoteIfNecessary(METADATA_KEYSPACE), // 引用元数据键空间名称
                quoteIfNecessary(CassandraAdmin.NAMESPACES_TABLE)) // 引用命名空间表名称
            .value(CassandraAdmin.NAMESPACES_NAME_COL, "ks1") // 设置name列的值为ks1
            .toString(); // 转换为CQL语句字符串

    String upsertKs2Query =
        QueryBuilder.insertInto( // 构建插入键空间ks2的CQL语句
                quoteIfNecessary(METADATA_KEYSPACE), // 引用元数据键空间名称
                quoteIfNecessary(CassandraAdmin.NAMESPACES_TABLE)) // 引用命名空间表名称
            .value(CassandraAdmin.NAMESPACES_NAME_COL, "ks2") // 设置name列的值为ks2
            .toString(); // 转换为CQL语句字符串
    verify(cassandraSession).execute(upsertKs1Query); // 验证执行了插入ks1的CQL语句
    verify(cassandraSession).execute(upsertKs2Query); // 验证执行了插入ks2的CQL语句
  }
} // 类结束，CassandraAdminTest测试类的右花括号
