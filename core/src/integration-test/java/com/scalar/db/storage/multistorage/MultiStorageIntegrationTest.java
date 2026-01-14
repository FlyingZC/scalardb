package com.scalar.db.storage.multistorage; // 多存储集成的测试包，用于测试MultiStorage功能

import com.google.common.collect.ImmutableList;
import com.scalar.db.api.Delete;
import com.scalar.db.api.DistributedStorage;
import com.scalar.db.api.DistributedStorageAdmin;
import com.scalar.db.api.Get;
import com.scalar.db.api.Mutation;
import com.scalar.db.api.Put;
import com.scalar.db.api.Result;
import com.scalar.db.api.Scan;
import com.scalar.db.api.Scanner;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.DataType;
import com.scalar.db.io.Key;
import com.scalar.db.service.StorageFactory;
import com.scalar.db.storage.cassandra.CassandraAdmin;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 测试实例生命周期设置为每个测试类一个实例，用于在测试方法间共享状态
public class MultiStorageIntegrationTest { // 多存储集成测试类，用于测试MultiStorage在不同存储后端（Cassandra和JDBC）之间的路由和操作

  private static final String TEST_NAME = "mstorage"; // 测试名称常量，用于创建唯一的命名空间和表名
  private static final String NAMESPACE1 = "int_test_" + TEST_NAME + "1"; // 第一个测试命名空间常量，用于测试表级映射
  private static final String NAMESPACE2 = "int_test_" + TEST_NAME + "2"; // 第二个测试命名空间常量，用于测试命名空间级映射
  private static final String TABLE1 = "test_table1"; // 第一个测试表名常量，将映射到Cassandra存储
  private static final String TABLE2 = "test_table2"; // 第二个测试表名常量，将映射到JDBC存储
  private static final String TABLE3 = "test_table3"; // 第三个测试表名常量，将使用默认存储（Cassandra）
  private static final String COL_NAME1 = "c1"; // 第一个列名常量，定义为分区键
  private static final String COL_NAME2 = "c2"; // 第二个列名常量，定义为普通文本列
  private static final String COL_NAME3 = "c3"; // 第三个列名常量，定义为普通整数列
  private static final String COL_NAME4 = "c4"; // 第四个列名常量，定义为聚类键
  private static final String COL_NAME5 = "c5"; // 第五个列名常量，定义为布尔类型列

  private static final TableMetadata TABLE_METADATA = // 表元数据常量，定义测试表的结构（列、分区键、聚类键）
      TableMetadata.newBuilder() // 使用构建器模式创建表元数据
          .addColumn(COL_NAME1, DataType.INT) // 添加整数类型的c1列
          .addColumn(COL_NAME2, DataType.TEXT) // 添加文本类型的c2列
          .addColumn(COL_NAME3, DataType.INT) // 添加整数类型的c3列
          .addColumn(COL_NAME4, DataType.INT) // 添加整数类型的c4列
          .addColumn(COL_NAME5, DataType.BOOLEAN) // 添加布尔类型的c5列
          .addPartitionKey(COL_NAME1) // 设置c1列为分区键，用于数据分片
          .addClusteringKey(COL_NAME4) // 设置c4列为聚类键，用于数据排序
          .build(); // 构建表元数据对象

  private DistributedStorage cassandra; // Cassandra分布式存储实例，用于直接操作Cassandra后端
  private DistributedStorageAdmin cassandraAdmin; // Cassandra管理实例，用于创建和删除Cassandra的命名空间和表
  private DistributedStorage jdbcDatabase; // JDBC分布式存储实例，用于直接操作JDBC数据库后端
  private DistributedStorageAdmin jdbcAdmin; // JDBC管理实例，用于创建和删除JDBC数据库的命名空间和表
  private MultiStorage multiStorage; // MultiStorage实例，被测试的主要对象，负责根据配置路由到不同的存储后端

  @BeforeAll // 在所有测试方法执行前只执行一次的方法注解
  public void beforeAll() throws ExecutionException { // 测试前的初始化方法，抛出执行异常
    initCassandraAndCassandraAdmin(); // 初始化Cassandra存储和管理实例
    initJdbcDatabaseAndJdbcAdmin(); // 初始化JDBC存储和管理实例
    initMultiStorage(); // 初始化MultiStorage实例，配置存储映射关系
  }

  private void initCassandraAndCassandraAdmin() throws ExecutionException { // 初始化Cassandra存储和管理实例的私有方法
    StorageFactory factory = // 创建存储工厂实例
        StorageFactory.create(MultiStorageEnv.getPropertiesForCassandra(TEST_NAME)); // 使用Cassandra配置属性创建工厂
    cassandraAdmin = factory.getStorageAdmin(); // 从工厂获取Cassandra管理实例
    createTables(cassandraAdmin); // 使用管理实例创建测试所需的表
    cassandra = factory.getStorage(); // 从工厂获取Cassandra存储实例
  }

  private void initJdbcDatabaseAndJdbcAdmin() throws ExecutionException { // 初始化JDBC存储和管理实例的私有方法
    StorageFactory factory = StorageFactory.create(MultiStorageEnv.getPropertiesForJdbc(TEST_NAME)); // 使用JDBC配置属性创建工厂
    jdbcAdmin = factory.getStorageAdmin(); // 从工厂获取JDBC管理实例
    createTables(jdbcAdmin); // 使用管理实例创建测试所需的表
    jdbcDatabase = factory.getStorage(); // 从工厂获取JDBC存储实例
  }

  private void createTables(DistributedStorageAdmin admin) throws ExecutionException { // 创建测试命名空间和表的私有方法
    admin.createNamespace(NAMESPACE1, true, getCreationOptions()); // 创建第一个测试命名空间，如果已存在则忽略
    for (String table : Arrays.asList(TABLE1, TABLE2, TABLE3)) { // 遍历三个测试表名
      admin.createTable(NAMESPACE1, table, TABLE_METADATA, true, getCreationOptions()); // 在第一个命名空间中创建每个表，如果已存在则忽略
    }
    admin.createNamespace(NAMESPACE2, true, getCreationOptions()); // 创建第二个测试命名空间，如果已存在则忽略
    admin.createTable(NAMESPACE2, TABLE1, TABLE_METADATA, true, getCreationOptions()); // 在第二个命名空间中创建第一个测试表
  }

  private Map<String, String> getCreationOptions() { // 获取表创建选项的私有方法
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1"); // 返回只包含复制因子为1的选项映射
  }

  private void initMultiStorage() { // 初始化MultiStorage实例并配置存储映射的私有方法
    Properties properties = new Properties(); // 创建配置属性对象
    properties.setProperty(DatabaseConfig.STORAGE, "multi-storage"); // 设置存储类型为multi-storage

    // Define storages, cassandra and jdbc
    properties.setProperty(MultiStorageConfig.STORAGES, "cassandra,jdbc"); // 定义可用的存储后端为cassandra和jdbc

    Properties propertiesForCassandra = MultiStorageEnv.getPropertiesForCassandra(TEST_NAME); // 获取Cassandra的配置属性
    for (String propertyName : propertiesForCassandra.stringPropertyNames()) { // 遍历Cassandra配置的所有属性名
      properties.setProperty( // 将Cassandra配置属性设置到MultiStorage配置中
          MultiStorageConfig.STORAGES // 存储配置前缀
              + ".cassandra." // Cassandra存储标识符
              + propertyName.substring(DatabaseConfig.PREFIX.length()), // 去除原始前缀后的属性名
          propertiesForCassandra.getProperty(propertyName)); // 属性值
    }

    Properties propertiesForJdbc = MultiStorageEnv.getPropertiesForJdbc(TEST_NAME); // 获取JDBC的配置属性
    for (String propertyName : propertiesForJdbc.stringPropertyNames()) { // 遍历JDBC配置的所有属性名
      properties.setProperty( // 将JDBC配置属性设置到MultiStorage配置中
          MultiStorageConfig.STORAGES // 存储配置前缀
              + ".jdbc." // JDBC存储标识符
              + propertyName.substring(DatabaseConfig.PREFIX.length()), // 去除原始前缀后的属性名
          propertiesForJdbc.getProperty(propertyName)); // 属性值
    }

    // Define table mapping from table1 to cassandra, and from table2 to jdbc
    properties.setProperty( // 设置表级映射配置
        MultiStorageConfig.TABLE_MAPPING, // 表映射配置键
        NAMESPACE1 + "." + TABLE1 + ":cassandra," + NAMESPACE1 + "." + TABLE2 + ":jdbc"); // 将table1映射到cassandra，table2映射到jdbc

    // Define namespace mapping from namespace2 to jdbc
    properties.setProperty(MultiStorageConfig.NAMESPACE_MAPPING, NAMESPACE2 + ":jdbc"); // 设置命名空间级映射，将namespace2映射到jdbc

    // The default storage is cassandra
    properties.setProperty(MultiStorageConfig.DEFAULT_STORAGE, "cassandra"); // 设置默认存储为cassandra，未映射的表将使用此存储

    // Add testName as a metadata schema suffix
    properties.setProperty( // 设置系统命名空间名称
        DatabaseConfig.SYSTEM_NAMESPACE_NAME, // 系统命名空间配置键
        DatabaseConfig.DEFAULT_SYSTEM_NAMESPACE_NAME + "_" + TEST_NAME); // 添加测试名称作为后缀，避免命名冲突

    // Metadata cache expiration time
    properties.setProperty(DatabaseConfig.METADATA_CACHE_EXPIRATION_TIME_SECS, "1"); // 设置元数据缓存过期时间为1秒，用于测试缓存更新

    multiStorage = new MultiStorage(new DatabaseConfig(properties)); // 使用配置创建MultiStorage实例
  }

  @BeforeEach // 在每个测试方法执行前执行的方法注解
  public void setUp() throws ExecutionException { // 每个测试前的准备方法
    truncateTables(cassandraAdmin); // 清空Cassandra中的测试表数据
    truncateTables(jdbcAdmin); // 清空JDBC数据库中的测试表数据
  }

  private void truncateTables(DistributedStorageAdmin admin) throws ExecutionException { // 清空测试表数据的私有方法
    for (String table : Arrays.asList(TABLE1, TABLE2, TABLE3)) { // 遍历三个测试表
      admin.truncateTable(NAMESPACE1, table); // 清空第一个命名空间中指定表的所有数据
    }
    admin.truncateTable(NAMESPACE2, TABLE1); // 清空第二个命名空间中第一个表的所有数据
  }

  @AfterAll // 在所有测试方法执行后只执行一次的方法注解
  public void afterAll() throws ExecutionException { // 测试后的清理方法
    multiStorage.close(); // 关闭MultiStorage实例，释放资源
    cleanUp(cassandra, cassandraAdmin); // 清理Cassandra相关的资源
    cleanUp(jdbcDatabase, jdbcAdmin); // 清理JDBC相关的资源
  }

  private void cleanUp(DistributedStorage storage, DistributedStorageAdmin admin) // 清理存储资源的私有方法
      throws ExecutionException { // 抛出执行异常
    storage.close(); // 关闭存储实例
    for (String table : Arrays.asList(TABLE1, TABLE2, TABLE3)) { // 遍历三个测试表
      admin.dropTable(NAMESPACE1, table); // 删除第一个命名空间中的每个表
    }
    admin.dropNamespace(NAMESPACE1); // 删除第一个命名空间

    admin.dropTable(NAMESPACE2, TABLE1); // 删除第二个命名空间中的第一个表
    admin.dropNamespace(NAMESPACE2); // 删除第二个命名空间
    admin.close(); // 关闭管理实例
  }

  @Test // 测试方法注解
  public void whenPutDataIntoTable1_DataShouldBeWrittenIntoCassandra() throws ExecutionException { // 测试向table1插入数据时，数据应该写入Cassandra存储
    // Arrange
    String namespace = NAMESPACE1; // 使用第一个测试命名空间
    String table = TABLE1; // 使用第一个测试表（映射到Cassandra）
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键，c1列值为1
    Key clusteringKey = Key.ofInt(COL_NAME4, 4); // 创建聚类键，c4列值为4
    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .textValue(COL_NAME2, "val2") // 设置c2列为文本值"val2"
            .intValue(COL_NAME3, 3) // 设置c3列为整数值3
            .booleanValue(COL_NAME5, true) // 设置c5列为布尔值true
            .build(); // 构建Put对象

    // Act
    multiStorage.put(put); // 通过MultiStorage执行Put操作

    // Assert
    Get get = // 创建Get操作对象
        Get.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build(); // 构建Get对象

    Optional<Result> result = multiStorage.get(get); // 通过MultiStorage执行Get操作
    assertThat(result.isPresent()).isTrue(); // 验证结果存在
    assertThat(getCol1Value(result.get())).isEqualTo(1); // 验证c1列值为1
    assertThat(getCol2Value(result.get())).isEqualTo("val2"); // 验证c2列值为"val2"
    assertThat(getCol3Value(result.get())).isEqualTo(3); // 验证c3列值为3
    assertThat(getCol4Value(result.get())).isEqualTo(4); // 验证c4列值为4
    assertThat(getCol5Value(result.get())).isTrue(); // 验证c5列值为true

    result = cassandra.get(get); // 直接从Cassandra获取数据
    assertThat(result.isPresent()).isTrue(); // 验证Cassandra中存在数据
    assertThat(getCol1Value(result.get())).isEqualTo(1); // 验证c1列值为1
    assertThat(getCol2Value(result.get())).isEqualTo("val2"); // 验证c2列值为"val2"
    assertThat(getCol3Value(result.get())).isEqualTo(3); // 验证c3列值为3
    assertThat(getCol4Value(result.get())).isEqualTo(4); // 验证c4列值为4
    assertThat(getCol5Value(result.get())).isTrue(); // 验证c5列值为true

    result = jdbcDatabase.get(get); // 直接从JDBC数据库获取数据
    assertThat(result.isPresent()).isFalse(); // 验证JDBC数据库中不存在数据，证明数据只写入了Cassandra
  }

  @Test // 测试方法注解
  public void whenPutDataIntoTable2_DataShouldBeWrittenIntoJdbcDatabase() // 测试向table2插入数据时，数据应该写入JDBC数据库
      throws ExecutionException { // 抛出执行异常
    // Arrange
    String namespace = NAMESPACE1; // 使用第一个测试命名空间
    String table = TABLE2; // 使用第二个测试表（映射到JDBC）
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键，c1列值为1
    Key clusteringKey = Key.ofInt(COL_NAME4, 4); // 创建聚类键，c4列值为4
    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .textValue(COL_NAME2, "val2") // 设置c2列为文本值"val2"
            .intValue(COL_NAME3, 3) // 设置c3列为整数值3
            .booleanValue(COL_NAME5, true) // 设置c5列为布尔值true
            .build(); // 构建Put对象

    // Act
    multiStorage.put(put); // 通过MultiStorage执行Put操作

    // Assert
    Get get = // 创建Get操作对象
        Get.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build(); // 构建Get对象

    Optional<Result> result = multiStorage.get(get); // 通过MultiStorage执行Get操作
    assertThat(result.isPresent()).isTrue(); // 验证结果存在
    assertThat(getCol1Value(result.get())).isEqualTo(1); // 验证c1列值为1
    assertThat(getCol2Value(result.get())).isEqualTo("val2"); // 验证c2列值为"val2"
    assertThat(getCol3Value(result.get())).isEqualTo(3); // 验证c3列值为3
    assertThat(getCol4Value(result.get())).isEqualTo(4); // 验证c4列值为4
    assertThat(getCol5Value(result.get())).isTrue(); // 验证c5列值为true

    result = cassandra.get(get); // 直接从Cassandra获取数据
    assertThat(result.isPresent()).isFalse(); // 验证Cassandra中不存在数据

    result = jdbcDatabase.get(get); // 直接从JDBC数据库获取数据
    assertThat(result.isPresent()).isTrue(); // 验证JDBC数据库中存在数据
    assertThat(getCol1Value(result.get())).isEqualTo(1); // 验证c1列值为1
    assertThat(getCol2Value(result.get())).isEqualTo("val2"); // 验证c2列值为"val2"
    assertThat(getCol3Value(result.get())).isEqualTo(3); // 验证c3列值为3
    assertThat(getCol4Value(result.get())).isEqualTo(4); // 验证c4列值为4
    assertThat(getCol5Value(result.get())).isTrue(); // 验证c5列值为true
  }

  @Test // 测试方法注解
  public void whenPutDataIntoTable3_DataShouldBeWrittenIntoDefaultStorage() // 测试向table3插入数据时，数据应该写入默认存储（Cassandra）
      throws ExecutionException { // 抛出执行异常
    // Arrange
    String namespace = NAMESPACE1; // 使用第一个测试命名空间
    String table = TABLE3; // 使用第三个测试表（未映射，使用默认存储）
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键，c1列值为1
    Key clusteringKey = Key.ofInt(COL_NAME4, 4); // 创建聚类键，c4列值为4

    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .textValue(COL_NAME2, "val2") // 设置c2列为文本值"val2"
            .intValue(COL_NAME3, 3) // 设置c3列为整数值3
            .booleanValue(COL_NAME5, true) // 设置c5列为布尔值true
            .build(); // 构建Put对象

    // Act
    multiStorage.put(put); // 通过MultiStorage执行Put操作

    // Assert
    Get get = // 创建Get操作对象
        Get.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build(); // 构建Get对象

    Optional<Result> result = multiStorage.get(get); // 通过MultiStorage执行Get操作
    assertThat(result.isPresent()).isTrue(); // 验证结果存在
    assertThat(getCol1Value(result.get())).isEqualTo(1); // 验证c1列值为1
    assertThat(getCol2Value(result.get())).isEqualTo("val2"); // 验证c2列值为"val2"
    assertThat(getCol3Value(result.get())).isEqualTo(3); // 验证c3列值为3
    assertThat(getCol4Value(result.get())).isEqualTo(4); // 验证c4列值为4
    assertThat(getCol5Value(result.get())).isTrue(); // 验证c5列值为true

    result = cassandra.get(get); // 直接从Cassandra获取数据
    assertThat(result.isPresent()).isTrue(); // 验证Cassandra中存在数据（因为Cassandra是默认存储）
    assertThat(getCol1Value(result.get())).isEqualTo(1); // 验证c1列值为1
    assertThat(getCol2Value(result.get())).isEqualTo("val2"); // 验证c2列值为"val2"
    assertThat(getCol3Value(result.get())).isEqualTo(3); // 验证c3列值为3
    assertThat(getCol4Value(result.get())).isEqualTo(4); // 验证c4列值为4
    assertThat(getCol5Value(result.get())).isTrue(); // 验证c5列值为true

    result = jdbcDatabase.get(get); // 直接从JDBC数据库获取数据
    assertThat(result.isPresent()).isFalse(); // 验证JDBC数据库中不存在数据
  }

  @Test // 测试方法注解
  public void whenScanDataFromTable1_DataShouldBeScannedFromCassandra() // 测试从table1扫描数据时，数据应该从Cassandra扫描
      throws ExecutionException, IOException { // 抛出执行异常和IO异常
    // Arrange
    String namespace = NAMESPACE1; // 使用第一个测试命名空间
    String table = TABLE1; // 使用第一个测试表（映射到Cassandra）
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键，c1列值为1
    Key clusteringKey1 = Key.ofInt(COL_NAME4, 0); // 创建第一个聚类键，c4列值为0
    Key clusteringKey2 = Key.ofInt(COL_NAME4, 1); // 创建第二个聚类键，c4列值为1
    Key clusteringKey3 = Key.ofInt(COL_NAME4, 2); // 创建第三个聚类键，c4列值为2

    cassandra.mutate( // 直接向Cassandra插入三条测试数据
        Arrays.asList( // 创建Put操作列表
            Put.newBuilder() // 第一条数据
                .namespace(namespace) // 设置命名空间
                .table(table) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .clusteringKey(clusteringKey1) // 设置聚类键为0
                .intValue(COL_NAME3, 2) // 设置c3列值为2
                .build(), // 构建Put对象
            Put.newBuilder() // 第二条数据
                .namespace(namespace) // 设置命名空间
                .table(table) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .clusteringKey(clusteringKey2) // 设置聚类键为1
                .intValue(COL_NAME3, 1) // 设置c3列值为1
                .build(), // 构建Put对象
            Put.newBuilder() // 第三条数据
                .namespace(namespace) // 设置命名空间
                .table(table) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .clusteringKey(clusteringKey3) // 设置聚类键为2
                .intValue(COL_NAME3, 0) // 设置c3列值为0
                .build())); // 构建Put对象

    // Act
    List<Result> results = // 通过MultiStorage执行扫描操作并获取所有结果
        scanAll( // 调用scanAll辅助方法获取所有扫描结果
            Scan.newBuilder() // 创建Scan操作对象
                .namespace(namespace) // 设置命名空间
                .table(table) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .build()); // 构建Scan对象

    // Assert
    assertThat(results.size()).isEqualTo(3); // 验证扫描结果包含3条记录
    assertThat(getCol1Value(results.get(0))).isEqualTo(1); // 验证第一条记录的c1列值为1
    assertThat(getCol3Value(results.get(0))).isEqualTo(2); // 验证第一条记录的c3列值为2
    assertThat(getCol4Value(results.get(0))).isEqualTo(0); // 验证第一条记录的c4列值为0
    assertThat(getCol1Value(results.get(1))).isEqualTo(1); // 验证第二条记录的c1列值为1
    assertThat(getCol3Value(results.get(1))).isEqualTo(1); // 验证第二条记录的c3列值为1
    assertThat(getCol4Value(results.get(1))).isEqualTo(1); // 验证第二条记录的c4列值为1
    assertThat(getCol1Value(results.get(2))).isEqualTo(1); // 验证第三条记录的c1列值为1
    assertThat(getCol3Value(results.get(2))).isEqualTo(0); // 验证第三条记录的c3列值为0
    assertThat(getCol4Value(results.get(2))).isEqualTo(2); // 验证第三条记录的c4列值为2
  }

  @Test // 测试方法注解
  public void whenScanDataFromTable2_DataShouldBeScannedFromJdbcDatabase() // 测试从table2扫描数据时，数据应该从JDBC数据库扫描
      throws ExecutionException, IOException { // 抛出执行异常和IO异常
    // Arrange
    String namespace = NAMESPACE1; // 使用第一个测试命名空间
    String table = TABLE2; // 使用第二个测试表（映射到JDBC）
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键，c1列值为1
    Key clusteringKey1 = Key.ofInt(COL_NAME4, 0); // 创建第一个聚类键，c4列值为0
    Key clusteringKey2 = Key.ofInt(COL_NAME4, 1); // 创建第二个聚类键，c4列值为1
    Key clusteringKey3 = Key.ofInt(COL_NAME4, 2); // 创建第三个聚类键，c4列值为2

    jdbcDatabase.mutate( // 直接向JDBC数据库插入三条测试数据
        Arrays.asList( // 创建Put操作列表
            Put.newBuilder() // 第一条数据
                .namespace(namespace) // 设置命名空间
                .table(table) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .clusteringKey(clusteringKey1) // 设置聚类键为0
                .intValue(COL_NAME3, 2) // 设置c3列值为2
                .build(), // 构建Put对象
            Put.newBuilder() // 第二条数据
                .namespace(namespace) // 设置命名空间
                .table(table) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .clusteringKey(clusteringKey2) // 设置聚类键为1
                .intValue(COL_NAME3, 1) // 设置c3列值为1
                .build(), // 构建Put对象
            Put.newBuilder() // 第三条数据
                .namespace(namespace) // 设置命名空间
                .table(table) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .clusteringKey(clusteringKey3) // 设置聚类键为2
                .intValue(COL_NAME3, 0) // 设置c3列值为0
                .build())); // 构建Put对象

    // Act
    List<Result> results = // 通过MultiStorage执行扫描操作并获取所有结果
        scanAll( // 调用scanAll辅助方法获取所有扫描结果
            Scan.newBuilder() // 创建Scan操作对象
                .namespace(namespace) // 设置命名空间
                .table(table) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .build()); // 构建Scan对象

    // Assert
    assertThat(results.size()).isEqualTo(3); // 验证扫描结果包含3条记录
    assertThat(getCol1Value(results.get(0))).isEqualTo(1); // 验证第一条记录的c1列值为1
    assertThat(getCol3Value(results.get(0))).isEqualTo(2); // 验证第一条记录的c3列值为2
    assertThat(getCol4Value(results.get(0))).isEqualTo(0); // 验证第一条记录的c4列值为0
    assertThat(getCol1Value(results.get(1))).isEqualTo(1); // 验证第二条记录的c1列值为1
    assertThat(getCol3Value(results.get(1))).isEqualTo(1); // 验证第二条记录的c3列值为1
    assertThat(getCol4Value(results.get(1))).isEqualTo(1); // 验证第二条记录的c4列值为1
    assertThat(getCol1Value(results.get(2))).isEqualTo(1); // 验证第三条记录的c1列值为1
    assertThat(getCol3Value(results.get(2))).isEqualTo(0); // 验证第三条记录的c3列值为0
    assertThat(getCol4Value(results.get(2))).isEqualTo(2); // 验证第三条记录的c4列值为2
  }

  @Test // 测试方法注解
  public void whenScanDataFromTable3_DataShouldBeScannedFromDefaultStorage() // 测试从table3扫描数据时，数据应该从默认存储（Cassandra）扫描
      throws IOException, ExecutionException { // 抛出IO异常和执行异常
    // Arrange
    String namespace = NAMESPACE1; // 使用第一个测试命名空间
    String table = TABLE3; // 使用第三个测试表（未映射，使用默认存储）
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键，c1列值为1
    Key clusteringKey1 = Key.ofInt(COL_NAME4, 0); // 创建第一个聚类键，c4列值为0
    Key clusteringKey2 = Key.ofInt(COL_NAME4, 1); // 创建第二个聚类键，c4列值为1
    Key clusteringKey3 = Key.ofInt(COL_NAME4, 2); // 创建第三个聚类键，c4列值为2

    cassandra.mutate( // 直接向Cassandra插入三条测试数据
        Arrays.asList( // 创建Put操作列表
            Put.newBuilder() // 第一条数据
                .namespace(namespace) // 设置命名空间
                .table(table) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .clusteringKey(clusteringKey1) // 设置聚类键为0
                .intValue(COL_NAME3, 2) // 设置c3列值为2
                .build(), // 构建Put对象
            Put.newBuilder() // 第二条数据
                .namespace(namespace) // 设置命名空间
                .table(table) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .clusteringKey(clusteringKey2) // 设置聚类键为1
                .intValue(COL_NAME3, 1) // 设置c3列值为1
                .build(), // 构建Put对象
            Put.newBuilder() // 第三条数据
                .namespace(namespace) // 设置命名空间
                .table(table) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .clusteringKey(clusteringKey3) // 设置聚类键为2
                .intValue(COL_NAME3, 0) // 设置c3列值为0
                .build())); // 构建Put对象

    // Act
    List<Result> results = // 通过MultiStorage执行扫描操作并获取所有结果
        scanAll( // 调用scanAll辅助方法获取所有扫描结果
            Scan.newBuilder() // 创建Scan操作对象
                .namespace(namespace) // 设置命名空间
                .table(table) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .build()); // 构建Scan对象

    // Assert
    assertThat(results.size()).isEqualTo(3); // 验证扫描结果包含3条记录
    assertThat(getCol1Value(results.get(0))).isEqualTo(1); // 验证第一条记录的c1列值为1
    assertThat(getCol3Value(results.get(0))).isEqualTo(2); // 验证第一条记录的c3列值为2
    assertThat(getCol4Value(results.get(0))).isEqualTo(0); // 验证第一条记录的c4列值为0
    assertThat(getCol1Value(results.get(1))).isEqualTo(1); // 验证第二条记录的c1列值为1
    assertThat(getCol3Value(results.get(1))).isEqualTo(1); // 验证第二条记录的c3列值为1
    assertThat(getCol4Value(results.get(1))).isEqualTo(1); // 验证第二条记录的c4列值为1
    assertThat(getCol1Value(results.get(2))).isEqualTo(1); // 验证第三条记录的c1列值为1
    assertThat(getCol3Value(results.get(2))).isEqualTo(0); // 验证第三条记录的c3列值为0
    assertThat(getCol4Value(results.get(2))).isEqualTo(2); // 验证第三条记录的c4列值为2
  }

  private List<Result> scanAll(Scan scan) throws ExecutionException, IOException { // 执行扫描并获取所有结果的辅助方法
    try (Scanner scanner = multiStorage.scan(scan)) { // 通过MultiStorage执行扫描操作，使用try-with-resources确保Scanner正确关闭
      return scanner.all(); // 返回扫描的所有结果
    }
  }

  @Test // 测试方法注解
  public void whenDeleteDataFromTable1_DataShouldBeDeletedFromCassandra() // 测试从table1删除数据时，数据应该从Cassandra删除
      throws ExecutionException { // 抛出执行异常
    // Arrange
    String namespace = NAMESPACE1; // 使用第一个测试命名空间
    String table = TABLE1; // 使用第一个测试表（映射到Cassandra）
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键，c1列值为1
    Key clusteringKey = Key.ofInt(COL_NAME4, 4); // 创建聚类键，c4列值为4
    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .intValue(COL_NAME3, 3) // 设置c3列值为3
            .build(); // 构建Put对象

    cassandra.put(put); // 直接向Cassandra插入测试数据
    jdbcDatabase.put(put); // 直接向JDBC数据库插入相同的测试数据

    // Act
    multiStorage.delete( // 通过MultiStorage执行Delete操作
        Delete.newBuilder() // 创建Delete操作对象
            .namespace(namespace) // 设置命名空间
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build()); // 构建Delete对象

    // Assert
    Get get = // 创建Get操作对象
        Get.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build(); // 构建Get对象

    Optional<Result> result = multiStorage.get(get); // 通过MultiStorage执行Get操作
    assertThat(result.isPresent()).isFalse(); // 验证MultiStorage中不存在数据

    result = cassandra.get(get); // 直接从Cassandra获取数据
    assertThat(result.isPresent()).isFalse(); // 验证Cassandra中数据已被删除

    result = jdbcDatabase.get(get); // 直接从JDBC数据库获取数据
    assertThat(result.isPresent()).isTrue(); // 验证JDBC数据库中数据仍然存在（证明只删除了Cassandra中的数据）
    assertThat(getCol1Value(result.get())).isEqualTo(1); // 验证c1列值为1
    assertThat(getCol3Value(result.get())).isEqualTo(3); // 验证c3列值为3
    assertThat(getCol4Value(result.get())).isEqualTo(4); // 验证c4列值为4
  }

  @Test // 测试方法注解
  public void whenDeleteDataFromTable2_DataShouldBeDeletedFromJdbcDatabase() // 测试从table2删除数据时，数据应该从JDBC数据库删除
      throws ExecutionException { // 抛出执行异常
    // Arrange
    String namespace = NAMESPACE1; // 使用第一个测试命名空间
    String table = TABLE2; // 使用第二个测试表（映射到JDBC）
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键，c1列值为1
    Key clusteringKey = Key.ofInt(COL_NAME4, 4); // 创建聚类键，c4列值为4
    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .intValue(COL_NAME3, 3) // 设置c3列值为3
            .build(); // 构建Put对象

    cassandra.put(put); // 直接向Cassandra插入测试数据
    jdbcDatabase.put(put); // 直接向JDBC数据库插入相同的测试数据

    // Act
    multiStorage.delete( // 通过MultiStorage执行Delete操作
        Delete.newBuilder() // 创建Delete操作对象
            .namespace(namespace) // 设置命名空间
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build()); // 构建Delete对象

    // Assert
    Get get = // 创建Get操作对象
        Get.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build(); // 构建Get对象

    Optional<Result> result = multiStorage.get(get); // 通过MultiStorage执行Get操作
    assertThat(result.isPresent()).isFalse(); // 验证MultiStorage中不存在数据

    result = cassandra.get(get); // 直接从Cassandra获取数据
    assertThat(result.isPresent()).isTrue(); // 验证Cassandra中数据仍然存在
    assertThat(getCol1Value(result.get())).isEqualTo(1); // 验证c1列值为1
    assertThat(getCol3Value(result.get())).isEqualTo(3); // 验证c3列值为3
    assertThat(getCol4Value(result.get())).isEqualTo(4); // 验证c4列值为4

    result = jdbcDatabase.get(get); // 直接从JDBC数据库获取数据
    assertThat(result.isPresent()).isFalse(); // 验证JDBC数据库中数据已被删除
  }

  @Test // 测试方法注解
  public void whenDeleteDataFromTable3_DataShouldBeDeletedFromDefaultStorage() // 测试从table3删除数据时，数据应该从默认存储（Cassandra）删除
      throws ExecutionException { // 抛出执行异常
    // Arrange
    String namespace = NAMESPACE1; // 使用第一个测试命名空间
    String table = TABLE3; // 使用第三个测试表（未映射，使用默认存储）
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键，c1列值为1
    Key clusteringKey = Key.ofInt(COL_NAME4, 4); // 创建聚类键，c4列值为4
    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .intValue(COL_NAME3, 3) // 设置c3列值为3
            .build(); // 构建Put对象

    cassandra.put(put); // 直接向Cassandra插入测试数据
    jdbcDatabase.put(put); // 直接向JDBC数据库插入相同的测试数据

    // Act
    multiStorage.delete( // 通过MultiStorage执行Delete操作
        Delete.newBuilder() // 创建Delete操作对象
            .namespace(namespace) // 设置命名空间
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build()); // 构建Delete对象

    // Assert
    Get get = // 创建Get操作对象
        Get.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build(); // 构建Get对象

    Optional<Result> result = multiStorage.get(get); // 通过MultiStorage执行Get操作
    assertThat(result.isPresent()).isFalse(); // 验证MultiStorage中不存在数据

    result = cassandra.get(get); // 直接从Cassandra获取数据
    assertThat(result.isPresent()).isFalse(); // 验证Cassandra中数据已被删除（因为Cassandra是默认存储）

    result = jdbcDatabase.get(get); // 直接从JDBC数据库获取数据
    assertThat(result.isPresent()).isTrue(); // 验证JDBC数据库中数据仍然存在
    assertThat(getCol1Value(result.get())).isEqualTo(1); // 验证c1列值为1
    assertThat(getCol3Value(result.get())).isEqualTo(3); // 验证c3列值为3
    assertThat(getCol4Value(result.get())).isEqualTo(4); // 验证c4列值为4
  }

  @Test // 测试方法注解
  public void whenMutateDataToTable1_ShouldExecuteForCassandra() throws ExecutionException { // 测试向table1执行mutate操作时，应该在Cassandra上执行
    // Arrange
    String namespace = NAMESPACE1; // 使用第一个测试命名空间
    String table = TABLE1; // 使用第一个测试表（映射到Cassandra）
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键，c1列值为1
    Key clusteringKey1 = Key.ofInt(COL_NAME4, 1); // 创建第一个聚类键，c4列值为1
    Key clusteringKey2 = Key.ofInt(COL_NAME4, 2); // 创建第二个聚类键，c4列值为2
    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey1) // 设置聚类键为1
            .intValue(COL_NAME3, 3) // 设置c3列值为3
            .build(); // 构建Put对象

    cassandra.put(put); // 直接向Cassandra插入初始数据
    jdbcDatabase.put(put); // 直接向JDBC数据库插入相同的初始数据

    // Act
    multiStorage.mutate( // 通过MultiStorage执行mutate操作（批量执行Put和Delete）
        Arrays.asList( // 创建Mutation操作列表
            Put.newBuilder() // 插入新数据
                .namespace(namespace) // 设置命名空间
                .table(table) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .clusteringKey(clusteringKey2) // 设置聚类键为2
                .intValue(COL_NAME3, 3) // 设置c3列值为3
                .build(), // 构建Put对象
            Delete.newBuilder() // 删除旧数据
                .namespace(namespace) // 设置命名空间
                .table(table) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .clusteringKey(clusteringKey1) // 设置聚类键为1
                .build())); // 构建Delete对象

    // Assert
    Get get1 = // 创建第一个Get操作对象，获取聚类键为1的数据
        Get.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey1) // 设置聚类键为1
            .build(); // 构建Get对象
    Get get2 = // 创建第二个Get操作对象，获取聚类键为2的数据
        Get.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间
            .table(table) // 设置分区键
            .partitionKey(partitionKey)
            .clusteringKey(clusteringKey2) // 设置聚类键为2
            .build(); // 构建Get对象

    Optional<Result> result = multiStorage.get(get1); // 通过MultiStorage获取聚类键为1的数据
    assertThat(result.isPresent()).isFalse(); // 验证数据已被删除
    result = multiStorage.get(get2); // 通过MultiStorage获取聚类键为2的数据
    assertThat(result.isPresent()).isTrue(); // 验证新数据存在
    assertThat(getCol1Value(result.get())).isEqualTo(1); // 验证c1列值为1
    assertThat(getCol3Value(result.get())).isEqualTo(3); // 验证c3列值为3
    assertThat(getCol4Value(result.get())).isEqualTo(2); // 验证c4列值为2

    result = cassandra.get(get1); // 直接从Cassandra获取聚类键为1的数据
    assertThat(result.isPresent()).isFalse(); // 验证Cassandra中数据已被删除
    result = cassandra.get(get2); // 直接从Cassandra获取聚类键为2的数据
    assertThat(result.isPresent()).isTrue(); // 验证Cassandra中新数据存在
    assertThat(getCol1Value(result.get())).isEqualTo(1); // 验证c1列值为1
    assertThat(getCol3Value(result.get())).isEqualTo(3); // 验证c3列值为3
    assertThat(getCol4Value(result.get())).isEqualTo(2); // 验证c4列值为2

    result = jdbcDatabase.get(get1); // 直接从JDBC数据库获取聚类键为1的数据
    assertThat(result.isPresent()).isTrue(); // 验证JDBC数据库中原始数据仍然存在
    assertThat(getCol1Value(result.get())).isEqualTo(1); // 验证c1列值为1
    assertThat(getCol3Value(result.get())).isEqualTo(3); // 验证c3列值为3
    assertThat(getCol4Value(result.get())).isEqualTo(1); // 验证c4列值为1
    result = jdbcDatabase.get(get2); // 直接从JDBC数据库获取聚类键为2的数据
    assertThat(result.isPresent()).isFalse(); // 验证JDBC数据库中没有新数据
  }

  @Test // 测试方法注解
  public void whenMutateDataToTable2_ShouldExecuteForJdbcDatabase() throws ExecutionException { // 测试向table2执行mutate操作时，应该在JDBC数据库上执行
    // Arrange
    String namespace = NAMESPACE1; // 使用第一个测试命名空间
    String table = TABLE2; // 使用第二个测试表（映射到JDBC）
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键，c1列值为1
    Key clusteringKey1 = Key.ofInt(COL_NAME4, 1); // 创建第一个聚类键，c4列值为1
    Key clusteringKey2 = Key.ofInt(COL_NAME4, 2); // 创建第二个聚类键，c4列值为2
    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey1) // 设置聚类键为1
            .intValue(COL_NAME3, 3) // 设置c3列值为3
            .build(); // 构建Put对象

    cassandra.put(put); // 直接向Cassandra插入初始数据
    jdbcDatabase.put(put); // 直接向JDBC数据库插入相同的初始数据

    // Act
    multiStorage.mutate( // 通过MultiStorage执行mutate操作（批量执行Put和Delete）
        Arrays.asList( // 创建Mutation操作列表
            Put.newBuilder() // 插入新数据
                .namespace(namespace) // 设置命名空间
                .table(table) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .clusteringKey(clusteringKey2) // 设置聚类键为2
                .intValue(COL_NAME3, 3) // 设置c3列值为3
                .build(), // 构建Put对象
            Delete.newBuilder() // 删除旧数据
                .namespace(namespace) // 设置命名空间
                .table(table) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .clusteringKey(clusteringKey1) // 设置聚类键为1
                .build())); // 构建Delete对象

    // Assert
    Get get1 = // 创建第一个Get操作对象，获取聚类键为1的数据
        Get.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey1) // 设置聚类键为1
            .build(); // 构建Get对象
    Get get2 = // 创建第二个Get操作对象，获取聚类键为2的数据
        Get.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间
            .table(table) // 设置分区键
            .partitionKey(partitionKey)
            .clusteringKey(clusteringKey2)
            .build(); // 构建Get对象

    Optional<Result> result = multiStorage.get(get1); // 通过MultiStorage获取聚类键为1的数据
    assertThat(result.isPresent()).isFalse(); // 验证数据已被删除
    result = multiStorage.get(get2); // 通过MultiStorage获取聚类键为2的数据
    assertThat(result.isPresent()).isTrue(); // 验证新数据存在
    assertThat(getCol1Value(result.get())).isEqualTo(1); // 验证c1列值为1
    assertThat(getCol3Value(result.get())).isEqualTo(3); // 验证c3列值为3
    assertThat(getCol4Value(result.get())).isEqualTo(2); // 验证c4列值为2

    result = cassandra.get(get1); // 直接从Cassandra获取聚类键为1的数据
    assertThat(result.isPresent()).isTrue(); // 验证Cassandra中原始数据仍然存在
    assertThat(getCol1Value(result.get())).isEqualTo(1); // 验证c1列值为1
    assertThat(getCol3Value(result.get())).isEqualTo(3); // 验证c3列值为3
    assertThat(getCol4Value(result.get())).isEqualTo(1); // 验证c4列值为1
    result = cassandra.get(get2); // 直接从Cassandra获取聚类键为2的数据
    assertThat(result.isPresent()).isFalse(); // 验证Cassandra中没有新数据

    result = jdbcDatabase.get(get1); // 直接从JDBC数据库获取聚类键为1的数据
    assertThat(result.isPresent()).isFalse(); // 验证JDBC数据库中数据已被删除
    result = jdbcDatabase.get(get2); // 直接从JDBC数据库获取聚类键为2的数据
    assertThat(result.isPresent()).isTrue(); // 验证JDBC数据库中新数据存在
    assertThat(getCol1Value(result.get())).isEqualTo(1); // 验证c1列值为1
    assertThat(getCol3Value(result.get())).isEqualTo(3); // 验证c3列值为3
    assertThat(getCol4Value(result.get())).isEqualTo(2); // 验证c4列值为2
  }

  @Test // 测试方法注解
  public void whenMutateDataToTable3_ShouldExecuteForDefaultStorage() throws ExecutionException { // 测试向table3执行mutate操作时，应该在默认存储（Cassandra）上执行
    // Arrange
    String namespace = NAMESPACE1; // 使用第一个测试命名空间
    String table = TABLE3; // 使用第三个测试表（未映射，使用默认存储）
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键，c1列值为1
    Key clusteringKey1 = Key.ofInt(COL_NAME4, 1); // 创建第一个聚类键，c4列值为1
    Key clusteringKey2 = Key.ofInt(COL_NAME4, 2); // 创建第二个聚类键，c4列值为2
    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey1) // 设置聚类键为1
            .intValue(COL_NAME3, 3) // 设置c3列值为3
            .build(); // 构建Put对象

    cassandra.put(put); // 直接向Cassandra插入初始数据
    jdbcDatabase.put(put); // 直接向JDBC数据库插入相同的初始数据

    // Act
    multiStorage.mutate( // 通过MultiStorage执行mutate操作（批量执行Put和Delete）
        Arrays.asList( // 创建Mutation操作列表
            Put.newBuilder() // 插入新数据
                .namespace(namespace) // 设置命名空间
                .table(table) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .clusteringKey(clusteringKey2) // 设置聚类键为2
                .intValue(COL_NAME3, 3) // 设置c3列值为3
                .build(), // 构建Put对象
            Delete.newBuilder() // 删除旧数据
                .namespace(namespace) // 设置命名空间
                .table(table) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .clusteringKey(clusteringKey1) // 设置聚类键为1
                .build())); // 构建Delete对象

    // Assert
    Get get1 = // 创建第一个Get操作对象，获取聚类键为1的数据
        Get.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey1) // 设置聚类键为1
            .build(); // 构建Get对象
    Get get2 = // 创建第二个Get操作对象，获取聚类键为2的数据
        Get.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间
            .table(table) // 设置分区键
            .partitionKey(partitionKey)
            .clusteringKey(clusteringKey2)
            .build(); // 构建Get对象

    Optional<Result> result = multiStorage.get(get1); // 通过MultiStorage获取聚类键为1的数据
    assertThat(result.isPresent()).isFalse(); // 验证数据已被删除
    result = multiStorage.get(get2); // 通过MultiStorage获取聚类键为2的数据
    assertThat(result.isPresent()).isTrue(); // 验证新数据存在
    assertThat(getCol1Value(result.get())).isEqualTo(1); // 验证c1列值为1
    assertThat(getCol3Value(result.get())).isEqualTo(3); // 验证c3列值为3
    assertThat(getCol4Value(result.get())).isEqualTo(2); // 验证c4列值为2

    result = cassandra.get(get1); // 直接从Cassandra获取聚类键为1的数据
    assertThat(result.isPresent()).isFalse(); // 验证Cassandra中数据已被删除
    result = cassandra.get(get2); // 直接从Cassandra获取聚类键为2的数据
    assertThat(result.isPresent()).isTrue(); // 验证Cassandra中新数据存在
    assertThat(getCol1Value(result.get())).isEqualTo(1); // 验证c1列值为1
    assertThat(getCol3Value(result.get())).isEqualTo(3); // 验证c3列值为3
    assertThat(getCol4Value(result.get())).isEqualTo(2); // 验证c4列值为2


    result = jdbcDatabase.get(get1); // 直接从JDBC数据库获取聚类键为1的数据
    assertThat(result.isPresent()).isTrue(); // 验证JDBC数据库中原始数据仍然存在
    assertThat(getCol1Value(result.get())).isEqualTo(1); // 验证c1列值为1
    assertThat(getCol3Value(result.get())).isEqualTo(3); // 验证c3列值为3
    assertThat(getCol4Value(result.get())).isEqualTo(1); // 验证c4列值为1
    result = jdbcDatabase.get(get2); // 直接从JDBC数据库获取聚类键为2的数据
    assertThat(result.isPresent()).isFalse(); // 验证JDBC数据库中没有新数据
  }

  @Test // 测试方法注解
  public void whenPutDataIntoTable1InNamespace2_DataShouldBeWrittenIntoJdbcDatabase() // 测试向namespace2的table1插入数据时，数据应该写入JDBC数据库（通过命名空间映射）
      throws ExecutionException { // 抛出执行异常
    // Arrange
    String namespace = NAMESPACE2; // 使用第二个测试命名空间（映射到JDBC）
    String table = TABLE1; // 使用第一个测试表
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键，c1列值为1
    Key clusteringKey = Key.ofInt(COL_NAME4, 4); // 创建聚类键，c4列值为4
    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间为NAMESPACE2
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .textValue(COL_NAME2, "val2") // 设置c2列为文本值"val2"
            .intValue(COL_NAME3, 3) // 设置c3列为整数值3
            .booleanValue(COL_NAME5, true) // 设置c5列为布尔值true
            .build(); // 构建Put对象

    // Act
    multiStorage.put(put); // 通过MultiStorage执行Put操作

    // Assert
    Get get = // 创建Get操作对象
        Get.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build(); // 构建Get对象

    Optional<Result> result = multiStorage.get(get); // 通过MultiStorage执行Get操作
    assertThat(result.isPresent()).isTrue(); // 验证结果存在
    assertThat(getCol1Value(result.get())).isEqualTo(1); // 验证c1列值为1
    assertThat(getCol2Value(result.get())).isEqualTo("val2"); // 验证c2列值为"val2"
    assertThat(getCol3Value(result.get())).isEqualTo(3); // 验证c3列值为3
    assertThat(getCol4Value(result.get())).isEqualTo(4); // 验证c4列值为4
    assertThat(getCol5Value(result.get())).isTrue(); // 验证c5列值为true

    result = cassandra.get(get); // 直接从Cassandra获取数据
    assertThat(result.isPresent()).isFalse(); // 验证Cassandra中不存在数据

    result = jdbcDatabase.get(get); // 直接从JDBC数据库获取数据
    assertThat(result.isPresent()).isTrue(); // 验证JDBC数据库中存在数据（通过命名空间映射到JDBC）
    assertThat(getCol1Value(result.get())).isEqualTo(1); // 验证c1列值为1
    assertThat(getCol2Value(result.get())).isEqualTo("val2"); // 验证c2列值为"val2"
    assertThat(getCol3Value(result.get())).isEqualTo(3); // 验证c3列值为3
    assertThat(getCol4Value(result.get())).isEqualTo(4); // 验证c4列值为4
    assertThat(getCol5Value(result.get())).isTrue(); // 验证c5列值为true
  }

  @Test // 测试方法注解
  public void whenScanDataFromTable1InNamespace2_DataShouldBeScannedFromJdbcDatabase() // 测试从namespace2的table1扫描数据时，数据应该从JDBC数据库扫描（通过命名空间映射）
      throws ExecutionException, IOException { // 抛出执行异常和IO异常
    // Arrange
    String namespace = NAMESPACE2; // 使用第二个测试命名空间（映射到JDBC）
    String table = TABLE1; // 使用第一个测试表
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键，c1列值为1
    Key clusteringKey1 = Key.ofInt(COL_NAME4, 0); // 创建第一个聚类键，c4列值为0
    Key clusteringKey2 = Key.ofInt(COL_NAME4, 1); // 创建第二个聚类键，c4列值为1
    Key clusteringKey3 = Key.ofInt(COL_NAME4, 2); // 创建第三个聚类键，c4列值为2

    jdbcDatabase.mutate( // 直接向JDBC数据库插入三条测试数据
        Arrays.asList( // 创建Put操作列表
            Put.newBuilder() // 第一条数据
                .namespace(namespace) // 设置命名空间为NAMESPACE2
                .table(table) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .clusteringKey(clusteringKey1) // 设置聚类键为0
                .intValue(COL_NAME3, 2) // 设置c3列值为2
                .build(), // 构建Put对象
            Put.newBuilder() // 第二条数据
                .namespace(namespace) // 设置命名空间为NAMESPACE2
                .table(table) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .clusteringKey(clusteringKey2) // 设置聚类键为1
                .intValue(COL_NAME3, 1) // 设置c3列值为1
                .build(), // 构建Put对象
            Put.newBuilder() // 第三条数据
                .namespace(namespace) // 设置命名空间为NAMESPACE2
                .table(table) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .clusteringKey(clusteringKey3) // 设置聚类键为2
                .intValue(COL_NAME3, 0) // 设置c3列值为0
                .build())); // 构建Put对象

    // Act
    List<Result> results = // 通过MultiStorage执行扫描操作并获取所有结果
        scanAll( // 调用scanAll辅助方法获取所有扫描结果
            Scan.newBuilder() // 创建Scan操作对象
                .namespace(namespace) // 设置命名空间为NAMESPACE2
                .table(table) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .build()); // 构建Scan对象

    // Assert
    assertThat(results.size()).isEqualTo(3); // 验证扫描结果包含3条记录
    assertThat(getCol1Value(results.get(0))).isEqualTo(1); // 验证第一条记录的c1列值为1
    assertThat(getCol3Value(results.get(0))).isEqualTo(2); // 验证第一条记录的c3列值为2
    assertThat(getCol4Value(results.get(0))).isEqualTo(0); // 验证第一条记录的c4列值为0
    assertThat(getCol1Value(results.get(1))).isEqualTo(1); // 验证第二条记录的c1列值为1
    assertThat(getCol3Value(results.get(1))).isEqualTo(1); // 验证第二条记录的c3列值为1
    assertThat(getCol4Value(results.get(1))).isEqualTo(1); // 验证第二条记录的c4列值为1
    assertThat(getCol1Value(results.get(2))).isEqualTo(1); // 验证第三条记录的c1列值为1
    assertThat(getCol3Value(results.get(2))).isEqualTo(0); // 验证第三条记录的c3列值为0
    assertThat(getCol4Value(results.get(2))).isEqualTo(2); // 验证第三条记录的c4列值为2
  }

  @Test // 测试方法注解
  public void whenDeleteDataFromTable1InNamespace2_DataShouldBeDeletedFromJdbcDatabase() // 测试从namespace2的table1删除数据时，数据应该从JDBC数据库删除（通过命名空间映射）
      throws ExecutionException { // 抛出执行异常
    // Arrange
    String namespace = NAMESPACE2; // 使用第二个测试命名空间（映射到JDBC）
    String table = TABLE1; // 使用第一个测试表
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键，c1列值为1
    Key clusteringKey = Key.ofInt(COL_NAME4, 4); // 创建聚类键，c4列值为4
    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间为NAMESPACE2
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .intValue(COL_NAME3, 3) // 设置c3列值为3
            .build(); // 构建Put对象

    cassandra.put(put); // 直接向Cassandra插入测试数据
    jdbcDatabase.put(put); // 直接向JDBC数据库插入相同的测试数据

    // Act
    multiStorage.delete( // 通过MultiStorage执行Delete操作
        Delete.newBuilder() // 创建Delete操作对象
            .namespace(namespace) // 设置命名空间为NAMESPACE2
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build()); // 构建Delete对象

    // Assert
    Get get = // 创建Get操作对象
        Get.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间为NAMESPACE2
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build(); // 构建Get对象

    Optional<Result> result = multiStorage.get(get); // 通过MultiStorage执行Get操作
    assertThat(result.isPresent()).isFalse(); // 验证MultiStorage中不存在数据

    result = cassandra.get(get); // 直接从Cassandra获取数据
    assertThat(result.isPresent()).isTrue(); // 验证Cassandra中数据仍然存在
    assertThat(getCol1Value(result.get())).isEqualTo(1); // 验证c1列值为1
    assertThat(getCol3Value(result.get())).isEqualTo(3); // 验证c3列值为3
    assertThat(getCol4Value(result.get())).isEqualTo(4); // 验证c4列值为4

    result = jdbcDatabase.get(get); // 直接从JDBC数据库获取数据
    assertThat(result.isPresent()).isFalse(); // 验证JDBC数据库中数据已被删除（通过命名空间映射到JDBC）
  }

  @Test // 测试方法注解
  public void whenMutateDataToTable1InNamespace2_ShouldExecuteForCassandra() // 测试向namespace2的table1执行mutate操作时，应该在JDBC数据库上执行（通过命名空间映射）
      throws ExecutionException { // 抛出执行异常
    // Arrange
    String namespace = NAMESPACE2; // 使用第二个测试命名空间（映射到JDBC）
    String table = TABLE1; // 使用第一个测试表
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键，c1列值为1
    Key clusteringKey1 = Key.ofInt(COL_NAME4, 1); // 创建第一个聚类键，c4列值为1
    Key clusteringKey2 = Key.ofInt(COL_NAME4, 2); // 创建第二个聚类键，c4列值为2
    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间为NAMESPACE2
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey1) // 设置聚类键为1
            .intValue(COL_NAME3, 3) // 设置c3列值为3
            .build(); // 构建Put对象

    cassandra.put(put); // 直接向Cassandra插入初始数据
    jdbcDatabase.put(put); // 直接向JDBC数据库插入相同的初始数据

    // Act
    multiStorage.mutate( // 通过MultiStorage执行mutate操作（批量执行Put和Delete）
        Arrays.asList( // 创建Mutation操作列表
            Put.newBuilder() // 插入新数据
                .namespace(namespace) // 设置命名空间为NAMESPACE2
                .table(table) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .clusteringKey(clusteringKey2) // 设置聚类键为2
                .intValue(COL_NAME3, 3) // 设置c3列值为3
                .build(), // 构建Put对象
            Delete.newBuilder() // 删除旧数据
                .namespace(namespace) // 设置命名空间为NAMESPACE2
                .table(table) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .clusteringKey(clusteringKey1) // 设置聚类键为1
                .build())); // 构建Delete对象

    // Assert
    Get get1 = // 创建第一个Get操作对象，获取聚类键为1的数据
        Get.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间为NAMESPACE2
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey1) // 设置聚类键为1
            .build(); // 构建Get对象
    Get get2 = // 创建第二个Get操作对象，获取聚类键为2的数据
        Get.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间为NAMESPACE2
            .table(table) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey2) // 设置聚类键为2
            .build(); // 构建Get对象

    Optional<Result> result = multiStorage.get(get1); // 通过MultiStorage获取聚类键为1的数据
    assertThat(result.isPresent()).isFalse(); // 验证数据已被删除
    result = multiStorage.get(get2); // 通过MultiStorage获取聚类键为2的数据
    assertThat(result.isPresent()).isTrue(); // 验证新数据存在
    assertThat(getCol1Value(result.get())).isEqualTo(1); // 验证c1列值为1
    assertThat(getCol3Value(result.get())).isEqualTo(3); // 验证c3列值为3
    assertThat(getCol4Value(result.get())).isEqualTo(2); // 验证c4列值为2

    result = cassandra.get(get1); // 直接从Cassandra获取聚类键为1的数据
    assertThat(result.isPresent()).isTrue(); // 验证Cassandra中原始数据仍然存在
    assertThat(getCol1Value(result.get())).isEqualTo(1); // 验证c1列值为1
    assertThat(getCol3Value(result.get())).isEqualTo(3); // 验证c3列值为3
    assertThat(getCol4Value(result.get())).isEqualTo(1); // 验证c4列值为1
    result = cassandra.get(get2); // 直接从Cassandra获取聚类键为2的数据
    assertThat(result.isPresent()).isFalse(); // 验证Cassandra中没有新数据

    result = jdbcDatabase.get(get1); // 直接从JDBC数据库获取聚类键为1的数据
    assertThat(result.isPresent()).isFalse(); // 验证JDBC数据库中数据已被删除（通过命名空间映射到JDBC）
    result = jdbcDatabase.get(get2); // 直接从JDBC数据库获取聚类键为2的数据
    assertThat(result.isPresent()).isTrue(); // 验证JDBC数据库中新数据存在
    assertThat(getCol1Value(result.get())).isEqualTo(1); // 验证c1列值为1
    assertThat(getCol3Value(result.get())).isEqualTo(3); // 验证c3列值为3
    assertThat(getCol4Value(result.get())).isEqualTo(2); // 验证c4列值为2
  }

  @Test // 测试方法注解
  public void whenCallMutateWithEmptyList_ShouldThrowIllegalArgumentException() { // 测试调用mutate方法时传入空列表应该抛出IllegalArgumentException
    // Arrange Act Assert
    assertThatThrownBy(() -> multiStorage.mutate(Collections.emptyList())) // 验证调用mutate方法传入空列表时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型为IllegalArgumentException
  }

  @Test // 测试方法注解
  public void operation_WhenDefaultNamespaceGiven_ShouldWorkProperly() { // 测试当使用默认命名空间时，所有操作应该正常工作
    Properties properties = MultiStorageEnv.getPropertiesForCassandra(TEST_NAME); // 获取Cassandra的配置属性
    properties.put(DatabaseConfig.DEFAULT_NAMESPACE_NAME, NAMESPACE1); // 设置默认命名空间为NAMESPACE1
    final DistributedStorage storageWithDefaultNamespace = // 创建带有默认命名空间的存储实例
        StorageFactory.create(properties).getStorage(); // 从工厂获取存储实例
    try { // try块用于确保资源正确释放
      Put putRecord1 = // 创建第一个Put操作对象，不指定命名空间（使用默认命名空间）
          Put.newBuilder() // 使用构建器模式
              .table(TABLE1) // 设置表名（不指定命名空间）
              .partitionKey(Key.ofInt(COL_NAME1, 0)) // 设置分区键，c1列值为0
              .clusteringKey(Key.ofInt(COL_NAME4, 1)) // 设置聚类键，c4列值为1
              .build(); // 构建Put对象
      Put putRecord2 = // 创建第二个Put操作对象，不指定命名空间（使用默认命名空间）
          Put.newBuilder() // 使用构建器模式
              .table(TABLE1) // 设置表名（不指定命名空间）
              .partitionKey(Key.ofInt(COL_NAME1, 0)) // 设置分区键，c1列值为0
              .clusteringKey(Key.ofInt(COL_NAME4, 2)) // 设置聚类键，c4列值为2
              .build(); // 构建Put对象
      Get getRecord1 = // 创建Get操作对象，不指定命名空间（使用默认命名空间）
          Get.newBuilder() // 使用构建器模式
              .table(TABLE1) // 设置表名（不指定命名空间）
              .partitionKey(Key.ofInt(COL_NAME1, 0)) // 设置分区键，c1列值为0
              .clusteringKey(Key.ofInt(COL_NAME4, 1)) // 设置聚类键，c4列值为1
              .build(); // 构建Get对象
      Scan scanAllRecords = Scan.newBuilder().table(TABLE1).all().build(); // 创建Scan操作对象，扫描所有记录
      Mutation updateRecord1 = // 创建更新操作对象，不指定命名空间（使用默认命名空间）
          Put.newBuilder() // 使用构建器模式
              .table(TABLE1) // 设置表名（不指定命名空间）
              .partitionKey(Key.ofInt(COL_NAME1, 0)) // 设置分区键，c1列值为0
              .clusteringKey(Key.ofInt(COL_NAME4, 1)) // 设置聚类键，c4列值为1
              .textValue(COL_NAME2, "foo") // 设置c2列为文本值"foo"
              .build(); // 构建Put对象
      Mutation deleteRecord2 = // 创建删除操作对象，不指定命名空间（使用默认命名空间）
          Delete.newBuilder() // 使用构建器模式
              .table(TABLE1) // 设置表名（不指定命名空间）
              .partitionKey(Key.ofInt(COL_NAME1, 0)) // 设置分区键，c1列值为0
              .clusteringKey(Key.ofInt(COL_NAME4, 2)) // 设置聚类键，c4列值为2
              .build(); // 构建Delete对象
      Delete deleteRecord1 = // 创建另一个删除操作对象，不指定命名空间（使用默认命名空间）
          Delete.newBuilder() // 使用构建器模式
              .table(TABLE1) // 设置表名（不指定命名空间）
              .partitionKey(Key.ofInt(COL_NAME1, 0)) // 设置分区键，c1列值为0
              .clusteringKey(Key.ofInt(COL_NAME4, 1)) // 设置聚类键，c4列值为1
              .build(); // 构建Delete对象

      // Act Assert
      Assertions.assertThatCode( // 验证执行代码块时不会抛出异常
              () -> { // 执行操作序列
                storageWithDefaultNamespace.put(putRecord1); // 插入第一条记录
                storageWithDefaultNamespace.put(putRecord2); // 插入第二条记录
                storageWithDefaultNamespace.get(getRecord1); // 获取第一条记录
                storageWithDefaultNamespace.scan(scanAllRecords).close(); // 扫描所有记录并关闭扫描器
                storageWithDefaultNamespace.mutate(ImmutableList.of(updateRecord1, deleteRecord2)); // 批量执行更新和删除
                storageWithDefaultNamespace.delete(deleteRecord1); // 删除第一条记录
              })
          .doesNotThrowAnyException(); // 验证没有抛出任何异常
    } finally { // finally块确保资源释放
      if (storageWithDefaultNamespace != null) { // 检查存储实例是否不为空
        storageWithDefaultNamespace.close(); // 关闭存储实例，释放资源
      }
    }
  }

  private int getCol1Value(Result result) { // 从结果中获取c1列值的辅助方法
    assertThat(result.contains(COL_NAME1)).isTrue(); // 验证结果包含c1列
    assertThat(result.isNull(COL_NAME1)).isFalse(); // 验证c1列不为null
    return result.getInt(COL_NAME1); // 返回c1列的整数值
  }

  private String getCol2Value(Result result) { // 从结果中获取c2列值的辅助方法
    assertThat(result.contains(COL_NAME2)).isTrue(); // 验证结果包含c2列
    assertThat(result.isNull(COL_NAME2)).isFalse(); // 验证c2列不为null
    return result.getText(COL_NAME2); // 返回c2列的文本值
  }

  private int getCol3Value(Result result) { // 从结果中获取c3列值的辅助方法
    assertThat(result.contains(COL_NAME3)).isTrue(); // 验证结果包含c3列
    assertThat(result.isNull(COL_NAME3)).isFalse(); // 验证c3列不为null
    return result.getInt(COL_NAME3); // 返回c3列的整数值
  }

  private int getCol4Value(Result result) { // 从结果中获取c4列值的辅助方法
    assertThat(result.contains(COL_NAME4)).isTrue(); // 验证结果包含c4列
    assertThat(result.isNull(COL_NAME4)).isFalse(); // 验证c4列不为null
    return result.getInt(COL_NAME4); // 返回c4列的整数值
  }

  private boolean getCol5Value(Result result) { // 从结果中获取c5列值的辅助方法
    assertThat(result.contains(COL_NAME5)).isTrue(); // 验证结果包含c5列
    assertThat(result.isNull(COL_NAME5)).isFalse(); // 验证c5列不为null
    return result.getBoolean(COL_NAME5); // 返回c5列的布尔值
  }
}