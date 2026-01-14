package com.scalar.db.storage.multistorage; // 多存储集成测试包，用于测试MultiStorageAdmin在各种存储后端的行为

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于编写流畅的断言语句
import static org.assertj.core.api.Assertions.assertThatCode; // 导入AssertJ的代码执行断言，用于验证代码执行是否抛出异常

import com.scalar.db.api.DistributedStorageAdmin; // 导入分布式存储管理接口，用于管理命名空间和表
import com.scalar.db.api.Scan; // 导入扫描操作相关类，用于定义扫描的排序顺序
import com.scalar.db.api.TableMetadata; // 导入表元数据类，用于描述表的结构信息
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类，用于解析和管理数据库配置参数
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常，表示存储操作过程中发生的错误
import com.scalar.db.io.DataType; // 导入数据类型枚举，定义ScalarDB支持的各种数据类型
import com.scalar.db.service.StorageFactory; // 导入存储工厂类，用于创建存储实例
import com.scalar.db.storage.cassandra.CassandraAdmin; // 导入Cassandra存储管理实现类
import java.util.Arrays; // 导入数组工具类，提供数组操作方法
import java.util.Collections; // 导入集合工具类，提供不可变集合和集合操作方法
import java.util.Map; // 导入Map接口，用于存储键值对
import java.util.Properties; // 导入Properties类，用于管理配置属性
import java.util.Set; // 导入Set接口，用于存储不重复的元素集合
import org.junit.jupiter.api.AfterAll; // 导入JUnit5的AfterAll注解，标记在所有测试方法执行后运行的方法
import org.junit.jupiter.api.BeforeAll; // 导入JUnit5的BeforeAll注解，标记在所有测试方法执行前运行的方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.junit.jupiter.api.TestInstance; // 导入JUnit5的TestInstance注解，用于控制测试实例的生命周期

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 设置测试实例生命周期为PER_CLASS，即所有测试方法共享同一个测试实例
public class MultiStorageAdminIntegrationTest { // 多存储管理集成测试类，用于验证MultiStorageAdmin在多存储环境下的正确性

  private static final String TEST_NAME = "mstorage_admin"; // 定义测试名称常量，用于生成唯一的命名空间和表名
  private static final String NAMESPACE1 = "int_test_" + TEST_NAME + "1"; // 定义第一个测试命名空间名称
  private static final String NAMESPACE2 = "int_test_" + TEST_NAME + "2"; // 定义第二个测试命名空间名称
  private static final String NAMESPACE3 = "int_test_" + TEST_NAME + "3"; // 定义第三个测试命名空间名称
  private static final String TABLE1 = "test_table1"; // 定义第一个测试表名称
  private static final String TABLE2 = "test_table2"; // 定义第二个测试表名称
  private static final String TABLE3 = "test_table3"; // 定义第三个测试表名称
  private static final String COL_NAME1 = "c1"; // 定义第一个列名常量
  private static final String COL_NAME2 = "c2"; // 定义第二个列名常量
  private static final String COL_NAME3 = "c3"; // 定义第三个列名常量
  private static final String COL_NAME4 = "c4"; // 定义第四个列名常量
  private static final String COL_NAME5 = "c5"; // 定义第五个列名常量

  private DistributedStorageAdmin cassandraAdmin; // Cassandra存储管理实例，用于操作Cassandra后端
  private DistributedStorageAdmin jdbcAdmin; // JDBC存储管理实例，用于操作JDBC后端
  private MultiStorageAdmin multiStorageAdmin; // 多存储管理实例，用于测试多存储路由和分发功能

  private String systemNamespaceName; // 系统命名空间名称，用于存储元数据

  @BeforeAll // 标记在所有测试方法执行前运行的方法
  public void beforeAll() throws ExecutionException { // 测试前初始化方法，抛出存储执行异常
    initCassandraAdmin(); // 初始化Cassandra存储管理实例并创建测试数据
    initJdbcAdmin(); // 初始化JDBC存储管理实例并创建测试数据
    initMultiStorageAdmin(); // 初始化多存储管理实例并配置存储映射
  }

  private Map<String, String> getCreationOptions() { // 获取命名空间创建选项的私有方法
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1"); // 返回只包含复制因子为1的配置映射，用于测试环境
  }

  private void initCassandraAdmin() throws ExecutionException { // 初始化Cassandra存储管理的私有方法
    StorageFactory factory = // 创建存储工厂实例
        StorageFactory.create(MultiStorageEnv.getPropertiesForCassandra(TEST_NAME)); // 使用Cassandra测试配置创建工厂
    cassandraAdmin = factory.getStorageAdmin(); // 从工厂获取Cassandra存储管理实例

    // create tables // 注释：创建表
    cassandraAdmin.createNamespace(NAMESPACE1, true, getCreationOptions()); // 创建第一个命名空间，如果已存在则忽略
    TableMetadata tableMetadata = // 构建表元数据对象
        TableMetadata.newBuilder() // 使用构建器模式创建表元数据
            .addPartitionKey(COL_NAME1) // 添加分区键c1
            .addClusteringKey(COL_NAME4) // 添加聚类键c4
            .addColumn(COL_NAME1, DataType.INT) // 添加列c1，类型为INT
            .addColumn(COL_NAME2, DataType.TEXT) // 添加列c2，类型为TEXT
            .addColumn(COL_NAME3, DataType.INT) // 添加列c3，类型为INT
            .addColumn(COL_NAME4, DataType.INT) // 添加列c4，类型为INT
            .addColumn(COL_NAME5, DataType.BOOLEAN) // 添加列c5，类型为BOOLEAN
            .build(); // 构建表元数据对象
    for (String table : Arrays.asList(TABLE1, TABLE2, TABLE3)) { // 遍历三个测试表名
      cassandraAdmin.createTable(NAMESPACE1, table, tableMetadata, true, getCreationOptions()); // 在第一个命名空间中创建表，如果已存在则忽略
    }

    cassandraAdmin.createNamespace(NAMESPACE2, true, getCreationOptions()); // 创建第二个命名空间，如果已存在则忽略
    cassandraAdmin.createTable(NAMESPACE2, TABLE1, tableMetadata, true, getCreationOptions()); // 在第二个命名空间中创建第一个测试表
  }

  private void initJdbcAdmin() throws ExecutionException { // 初始化JDBC存储管理的私有方法
    StorageFactory factory = StorageFactory.create(MultiStorageEnv.getPropertiesForJdbc(TEST_NAME)); // 使用JDBC测试配置创建存储工厂
    jdbcAdmin = factory.getStorageAdmin(); // 从工厂获取JDBC存储管理实例

    // create tables // 注释：创建表
    jdbcAdmin.createNamespace(NAMESPACE1, true); // 创建第一个命名空间，如果已存在则忽略
    TableMetadata tableMetadata = // 构建表元数据对象
        TableMetadata.newBuilder() // 使用构建器模式创建表元数据
            .addColumn(COL_NAME1, DataType.TEXT) // 添加列c1，类型为TEXT
            .addColumn(COL_NAME2, DataType.INT) // 添加列c2，类型为INT
            .addColumn(COL_NAME3, DataType.BOOLEAN) // 添加列c3，类型为BOOLEAN
            .addPartitionKey(COL_NAME1) // 添加分区键c1
            .build(); // 构建表元数据对象
    for (String table : Arrays.asList(TABLE1, TABLE2, TABLE3)) { // 遍历三个测试表名
      jdbcAdmin.createTable(NAMESPACE1, table, tableMetadata, true); // 在第一个命名空间中创建表，如果已存在则忽略
    }

    jdbcAdmin.createNamespace(NAMESPACE2, true); // 创建第二个命名空间，如果已存在则忽略
    jdbcAdmin.createTable(NAMESPACE2, TABLE1, tableMetadata, true); // 在第二个命名空间中创建第一个测试表
  }

  private void initMultiStorageAdmin() { // 初始化多存储管理实例的私有方法
    Properties properties = new Properties(); // 创建配置属性对象
    properties.setProperty(DatabaseConfig.STORAGE, "multi-storage"); // 设置存储类型为多存储

    // Define storages, cassandra and jdbc // 注释：定义存储后端，包括cassandra和jdbc
    properties.setProperty(MultiStorageConfig.STORAGES, "cassandra,jdbc"); // 设置可用的存储后端列表

    Properties propertiesForCassandra = MultiStorageEnv.getPropertiesForCassandra(TEST_NAME); // 获取Cassandra的配置属性
    for (String propertyName : propertiesForCassandra.stringPropertyNames()) { // 遍历Cassandra配置的所有属性名
      properties.setProperty( // 设置多存储配置中的Cassandra属性
          MultiStorageConfig.STORAGES // 使用存储配置前缀
              + ".cassandra." // 添加cassandra存储标识
              + propertyName.substring(DatabaseConfig.PREFIX.length()), // 去除原始配置前缀
          propertiesForCassandra.getProperty(propertyName)); // 设置属性值
    }

    Properties propertiesForJdbc = MultiStorageEnv.getPropertiesForJdbc(TEST_NAME); // 获取JDBC的配置属性
    for (String propertyName : propertiesForJdbc.stringPropertyNames()) { // 遍历JDBC配置的所有属性名
      properties.setProperty( // 设置多存储配置中的JDBC属性
          MultiStorageConfig.STORAGES // 使用存储配置前缀
              + ".jdbc." // 添加jdbc存储标识
              + propertyName.substring(DatabaseConfig.PREFIX.length()), // 去除原始配置前缀
          propertiesForJdbc.getProperty(propertyName)); // 设置属性值
    }

    // Define table mapping from table1 in namespace1 to cassandra, and from table2 in namespace1 to jdbc // 注释：定义表映射规则
    properties.setProperty( // 设置表映射配置
        MultiStorageConfig.TABLE_MAPPING, // 使用表映射配置键
        NAMESPACE1 + "." + TABLE1 + ":cassandra," + NAMESPACE1 + "." + TABLE2 + ":jdbc"); // 将namespace1.table1映射到cassandra，namespace1.table2映射到jdbc

    // Define namespace mapping from namespace2 and namespace3 to jdbc // 注释：定义命名空间映射规则
    properties.setProperty( // 设置命名空间映射配置
        MultiStorageConfig.NAMESPACE_MAPPING, NAMESPACE2 + ":jdbc," + NAMESPACE3 + ":jdbc"); // 将namespace2和namespace3映射到jdbc

    // The default storage is cassandra // 注释：设置默认存储为cassandra
    properties.setProperty(MultiStorageConfig.DEFAULT_STORAGE, "cassandra"); // 设置默认存储后端为cassandra

    // Add testName as a metadata schema suffix // 注释：添加测试名称作为元数据模式后缀
    properties.setProperty( // 设置系统命名空间名称
        DatabaseConfig.SYSTEM_NAMESPACE_NAME, // 使用系统命名空间配置键
        DatabaseConfig.DEFAULT_SYSTEM_NAMESPACE_NAME + "_" + TEST_NAME); // 在默认系统命名空间后添加测试名称后缀

    // Metadata cache expiration time // 注释：设置元数据缓存过期时间
    properties.setProperty(DatabaseConfig.METADATA_CACHE_EXPIRATION_TIME_SECS, "1"); // 设置元数据缓存过期时间为1秒，用于测试缓存刷新

    DatabaseConfig databaseConfig = new DatabaseConfig(properties); // 使用配置属性创建数据库配置对象
    multiStorageAdmin = new MultiStorageAdmin(databaseConfig); // 使用数据库配置创建多存储管理实例

    systemNamespaceName = databaseConfig.getSystemNamespaceName(); // 保存系统命名空间名称供后续测试使用
  }

  @AfterAll // 标记在所有测试方法执行后运行的方法
  public void afterAll() throws ExecutionException { // 测试后清理方法，抛出存储执行异常
    multiStorageAdmin.close(); // 关闭多存储管理实例
    cleanUp(cassandraAdmin); // 清理Cassandra中的测试数据
    cleanUp(jdbcAdmin); // 清理JDBC中的测试数据
  }

  private void cleanUp(DistributedStorageAdmin admin) throws ExecutionException { // 清理指定存储管理实例的私有方法
    for (String table : Arrays.asList(TABLE1, TABLE2, TABLE3)) { // 遍历三个测试表名
      admin.dropTable(NAMESPACE1, table); // 删除第一个命名空间中的表
    }
    admin.dropNamespace(NAMESPACE1); // 删除第一个命名空间
    admin.dropTable(NAMESPACE2, TABLE1); // 删除第二个命名空间中的第一个测试表
    admin.dropNamespace(NAMESPACE2); // 删除第二个命名空间
    admin.close(); // 关闭存储管理实例
  }

  @Test // 标记测试方法
  public void ddlOperationsTest() throws ExecutionException { // 测试DDL操作（数据定义语言）的测试方法
    // createNamespace // 注释：测试创建命名空间
    multiStorageAdmin.createNamespace(NAMESPACE3, true, getCreationOptions()); // 通过多存储管理创建第三个命名空间
    assertThat(cassandraAdmin.namespaceExists(NAMESPACE3)).isFalse(); // 验证Cassandra中不存在该命名空间（因为namespace3映射到jdbc）
    assertThat(jdbcAdmin.namespaceExists(NAMESPACE3)).isTrue(); // 验证JDBC中存在该命名空间

    // createTable // 注释：测试创建表
    multiStorageAdmin.createTable( // 通过多存储管理创建表
        NAMESPACE3, // 在第三个命名空间中
        TABLE1, // 创建第一个测试表
        TableMetadata.newBuilder() // 使用构建器模式构建表元数据
            .addColumn(COL_NAME1, DataType.TEXT) // 添加列c1，类型为TEXT
            .addColumn(COL_NAME2, DataType.INT) // 添加列c2，类型为INT
            .addColumn(COL_NAME3, DataType.BOOLEAN) // 添加列c3，类型为BOOLEAN
            .addPartitionKey(COL_NAME1) // 添加分区键c1
            .build(), // 构建表元数据对象
        true, // 如果表已存在则忽略
        getCreationOptions()); // 使用创建选项

    assertThat(jdbcAdmin.getNamespaceTableNames(NAMESPACE3).contains(TABLE1)).isTrue(); // 验证JDBC中存在该表

    // truncateTable // 注释：测试清空表
    assertThatCode(() -> multiStorageAdmin.truncateTable(NAMESPACE3, TABLE1)) // 验证清空表操作不抛出异常
        .doesNotThrowAnyException(); // 断言不抛出任何异常

    // dropTable // 注释：测试删除表
    multiStorageAdmin.dropTable(NAMESPACE3, TABLE1); // 通过多存储管理删除表

    assertThat(jdbcAdmin.getNamespaceTableNames(NAMESPACE3).contains(TABLE1)).isFalse(); // 验证JDBC中该表已被删除

    // dropNamespace // 注释：测试删除命名空间
    multiStorageAdmin.dropNamespace(NAMESPACE3); // 通过多存储管理删除命名空间
    assertThat(jdbcAdmin.namespaceExists(NAMESPACE3)).isFalse(); // 验证JDBC中该命名空间已被删除
  }

  @Test // 标记测试方法
  public void getTableMetadata_ForTable1InNamespace1_ShouldReturnMetadataFromCassandraAdmin() // 测试获取namespace1中table1的元数据应从CassandraAdmin获取
      throws ExecutionException { // 抛出存储执行异常
    // Arrange // 注释：准备测试数据
    String namespace = NAMESPACE1; // 设置命名空间为第一个测试命名空间
    String table = TABLE1; // 设置表名为第一个测试表

    // Act // 注释：执行测试操作
    TableMetadata tableMetadata = multiStorageAdmin.getTableMetadata(namespace, table); // 通过多存储管理获取表元数据

    // Assert // 注释：断言测试结果
    assertThat(tableMetadata).isNotNull(); // 验证表元数据不为空
    assertThat(tableMetadata.getPartitionKeyNames().size()).isEqualTo(1); // 验证分区键数量为1
    assertThat(tableMetadata.getPartitionKeyNames().iterator().next()).isEqualTo(COL_NAME1); // 验证分区键为c1

    assertThat(tableMetadata.getClusteringKeyNames().size()).isEqualTo(1); // 验证聚类键数量为1
    assertThat(tableMetadata.getClusteringKeyNames().iterator().next()).isEqualTo(COL_NAME4); // 验证聚类键为c4

    assertThat(tableMetadata.getColumnNames().size()).isEqualTo(5); // 验证列数量为5
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME1)).isTrue(); // 验证包含列c1
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME2)).isTrue(); // 验证包含列c2
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME3)).isTrue(); // 验证包含列c3
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME4)).isTrue(); // 验证包含列c4
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME5)).isTrue(); // 验证包含列c5

    assertThat(tableMetadata.getColumnDataType(COL_NAME1)).isEqualTo(DataType.INT); // 验证列c1的数据类型为INT
    assertThat(tableMetadata.getColumnDataType(COL_NAME2)).isEqualTo(DataType.TEXT); // 验证列c2的数据类型为TEXT
    assertThat(tableMetadata.getColumnDataType(COL_NAME3)).isEqualTo(DataType.INT); // 验证列c3的数据类型为INT
    assertThat(tableMetadata.getColumnDataType(COL_NAME4)).isEqualTo(DataType.INT); // 验证列c4的数据类型为INT
    assertThat(tableMetadata.getColumnDataType(COL_NAME5)).isEqualTo(DataType.BOOLEAN); // 验证列c5的数据类型为BOOLEAN

    assertThat(tableMetadata.getClusteringOrder(COL_NAME1)).isNull(); // 验证列c1没有聚类顺序
    assertThat(tableMetadata.getClusteringOrder(COL_NAME2)).isNull(); // 验证列c2没有聚类顺序
    assertThat(tableMetadata.getClusteringOrder(COL_NAME3)).isNull(); // 验证列c3没有聚类顺序
    assertThat(tableMetadata.getClusteringOrder(COL_NAME4)).isEqualTo(Scan.Ordering.Order.ASC); // 验证列c4的聚类顺序为升序
    assertThat(tableMetadata.getClusteringOrder(COL_NAME5)).isNull(); // 验证列c5没有聚类顺序

    assertThat(tableMetadata.getSecondaryIndexNames()).isEmpty(); // 验证没有二级索引
  }

  @Test // 标记测试方法
  public void getTableMetadata_ForTable2InNamespace1_ShouldReturnMetadataFromJdbcAdmin() // 测试获取namespace1中table2的元数据应从JdbcAdmin获取
      throws ExecutionException { // 抛出存储执行异常
    // Arrange // 注释：准备测试数据
    String namespace = NAMESPACE1; // 设置命名空间为第一个测试命名空间
    String table = TABLE2; // 设置表名为第二个测试表

    // Act // 注释：执行测试操作
    TableMetadata tableMetadata = multiStorageAdmin.getTableMetadata(namespace, table); // 通过多存储管理获取表元数据

    // Assert // 注释：断言测试结果
    assertThat(tableMetadata).isNotNull(); // 验证表元数据不为空
    assertThat(tableMetadata.getPartitionKeyNames().size()).isEqualTo(1); // 验证分区键数量为1
    assertThat(tableMetadata.getPartitionKeyNames().iterator().next()).isEqualTo(COL_NAME1); // 验证分区键为c1

    assertThat(tableMetadata.getClusteringKeyNames()).isEmpty(); // 验证没有聚类键

    assertThat(tableMetadata.getColumnNames().size()).isEqualTo(3); // 验证列数量为3
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME1)).isTrue(); // 验证包含列c1
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME2)).isTrue(); // 验证包含列c2
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME3)).isTrue(); // 验证包含列c3

    assertThat(tableMetadata.getColumnDataType(COL_NAME1)).isEqualTo(DataType.TEXT); // 验证列c1的数据类型为TEXT
    assertThat(tableMetadata.getColumnDataType(COL_NAME2)).isEqualTo(DataType.INT); // 验证列c2的数据类型为INT
    assertThat(tableMetadata.getColumnDataType(COL_NAME3)).isEqualTo(DataType.BOOLEAN); // 验证列c3的数据类型为BOOLEAN

    assertThat(tableMetadata.getClusteringOrder(COL_NAME1)).isNull(); // 验证列c1没有聚类顺序
    assertThat(tableMetadata.getClusteringOrder(COL_NAME2)).isNull(); // 验证列c2没有聚类顺序
    assertThat(tableMetadata.getClusteringOrder(COL_NAME3)).isNull(); // 验证列c3没有聚类顺序

    assertThat(tableMetadata.getSecondaryIndexNames()).isEmpty(); // 验证没有二级索引
  }

  @Test // 标记测试方法
  public void getTableMetadata_ForTable3InNamespace1_ShouldReturnMetadataFromDefaultAdmin() // 测试获取namespace1中table3的元数据应从默认Admin（Cassandra）获取
      throws ExecutionException { // 抛出存储执行异常
    // Arrange // 注释：准备测试数据
    String namespace = NAMESPACE1; // 设置命名空间为第一个测试命名空间
    String table = TABLE3; // 设置表名为第三个测试表

    // Act // 注释：执行测试操作
    TableMetadata tableMetadata = multiStorageAdmin.getTableMetadata(namespace, table); // 通过多存储管理获取表元数据

    // Assert // 注释：断言测试结果
    assertThat(tableMetadata).isNotNull(); // 验证表元数据不为空
    assertThat(tableMetadata.getPartitionKeyNames().size()).isEqualTo(1); // 验证分区键数量为1
    assertThat(tableMetadata.getPartitionKeyNames().iterator().next()).isEqualTo(COL_NAME1); // 验证分区键为c1

    assertThat(tableMetadata.getClusteringKeyNames().size()).isEqualTo(1); // 验证聚类键数量为1
    assertThat(tableMetadata.getClusteringKeyNames().iterator().next()).isEqualTo(COL_NAME4); // 验证聚类键为c4

    assertThat(tableMetadata.getColumnNames().size()).isEqualTo(5); // 验证列数量为5
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME1)).isTrue(); // 验证包含列c1
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME2)).isTrue(); // 验证包含列c2
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME3)).isTrue(); // 验证包含列c3
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME4)).isTrue(); // 验证包含列c4
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME5)).isTrue(); // 验证包含列c5

    assertThat(tableMetadata.getColumnDataType(COL_NAME1)).isEqualTo(DataType.INT); // 验证列c1的数据类型为INT
    assertThat(tableMetadata.getColumnDataType(COL_NAME2)).isEqualTo(DataType.TEXT); // 验证列c2的数据类型为TEXT
    assertThat(tableMetadata.getColumnDataType(COL_NAME3)).isEqualTo(DataType.INT); // 验证列c3的数据类型为INT
    assertThat(tableMetadata.getColumnDataType(COL_NAME4)).isEqualTo(DataType.INT); // 验证列c4的数据类型为INT
    assertThat(tableMetadata.getColumnDataType(COL_NAME5)).isEqualTo(DataType.BOOLEAN); // 验证列c5的数据类型为BOOLEAN

    assertThat(tableMetadata.getClusteringOrder(COL_NAME1)).isNull(); // 验证列c1没有聚类顺序
    assertThat(tableMetadata.getClusteringOrder(COL_NAME2)).isNull(); // 验证列c2没有聚类顺序
    assertThat(tableMetadata.getClusteringOrder(COL_NAME3)).isNull(); // 验证列c3没有聚类顺序
    assertThat(tableMetadata.getClusteringOrder(COL_NAME4)).isEqualTo(Scan.Ordering.Order.ASC); // 验证列c4的聚类顺序为升序
    assertThat(tableMetadata.getClusteringOrder(COL_NAME5)).isNull(); // 验证列c5没有聚类顺序

    assertThat(tableMetadata.getSecondaryIndexNames()).isEmpty(); // 验证没有二级索引
  }

  @Test // 标记测试方法
  public void getTableMetadata_ForWrongTable_ShouldReturnNull() throws ExecutionException { // 测试获取不存在的表元数据应返回null
    // Arrange // 注释：准备测试数据
    String namespace = "wrong_ns"; // 设置不存在的命名空间
    String table = "wrong_table"; // 设置不存在的表名

    // Act // 注释：执行测试操作
    TableMetadata tableMetadata = multiStorageAdmin.getTableMetadata(namespace, table); // 通过多存储管理获取表元数据

    // Assert // 注释：断言测试结果
    assertThat(tableMetadata).isNull(); // 验证表元数据为null
  }

  @Test // 标记测试方法
  public void getTableMetadata_ForTable1InNamespace2_ShouldReturnMetadataFromJdbcAdmin() // 测试获取namespace2中table1的元数据应从JdbcAdmin获取（因为namespace2映射到jdbc）
      throws ExecutionException { // 抛出存储执行异常
    // Arrange // 注释：准备测试数据
    String namespace = NAMESPACE2; // 设置命名空间为第二个测试命名空间
    String table = TABLE1; // 设置表名为第一个测试表

    // Act // 注释：执行测试操作
    TableMetadata tableMetadata = multiStorageAdmin.getTableMetadata(namespace, table); // 通过多存储管理获取表元数据

    // Assert // 注释：断言测试结果
    assertThat(tableMetadata).isNotNull(); // 验证表元数据不为空
    assertThat(tableMetadata.getPartitionKeyNames().size()).isEqualTo(1); // 验证分区键数量为1
    assertThat(tableMetadata.getPartitionKeyNames().iterator().next()).isEqualTo(COL_NAME1); // 验证分区键为c1

    assertThat(tableMetadata.getClusteringKeyNames()).isEmpty(); // 验证没有聚类键

    assertThat(tableMetadata.getColumnNames().size()).isEqualTo(3); // 验证列数量为3
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME1)).isTrue(); // 验证包含列c1
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME2)).isTrue(); // 验证包含列c2
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME3)).isTrue(); // 验证包含列c3

    assertThat(tableMetadata.getColumnDataType(COL_NAME1)).isEqualTo(DataType.TEXT); // 验证列c1的数据类型为TEXT
    assertThat(tableMetadata.getColumnDataType(COL_NAME2)).isEqualTo(DataType.INT); // 验证列c2的数据类型为INT
    assertThat(tableMetadata.getColumnDataType(COL_NAME3)).isEqualTo(DataType.BOOLEAN); // 验证列c3的数据类型为BOOLEAN

    assertThat(tableMetadata.getClusteringOrder(COL_NAME1)).isNull(); // 验证列c1没有聚类顺序
    assertThat(tableMetadata.getClusteringOrder(COL_NAME2)).isNull(); // 验证列c2没有聚类顺序
    assertThat(tableMetadata.getClusteringOrder(COL_NAME3)).isNull(); // 验证列c3没有聚类顺序

    assertThat(tableMetadata.getSecondaryIndexNames()).isEmpty(); // 验证没有二级索引
  }

  @Test // 标记测试方法
  public void getNamespaceNames_ShouldReturnExistingNamespaces() throws ExecutionException { // 测试获取所有命名空间名称应返回存在的命名空间
    // Arrange // 注释：准备测试数据（无需额外准备）

    // Act // 注释：执行测试操作
    Set<String> namespaces = multiStorageAdmin.getNamespaceNames(); // 通过多存储管理获取所有命名空间名称

    // Assert // 注释：断言测试结果
    assertThat(namespaces).containsExactlyInAnyOrder(NAMESPACE1, NAMESPACE2, systemNamespaceName); // 验证返回的命名空间包含NAMESPACE1、NAMESPACE2和系统命名空间
  }
}