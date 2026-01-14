package com.scalar.db.storage.jdbc; // JDBC数据库存储包，包含JDBC相关的集成测试类

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库，用于测试断言

import com.scalar.db.api.DistributedStorage; // 导入分布式存储接口
import com.scalar.db.api.DistributedStorageWithReservedKeywordIntegrationTestBase; // 导入保留关键字集成测试基类
import com.scalar.db.api.Get; // 导入Get操作API
import com.scalar.db.api.Put; // 导入Put操作API
import com.scalar.db.api.Result; // 导入结果对象API
import com.scalar.db.api.Scan; // 导入Scan操作API
import com.scalar.db.api.Scanner; // 导入扫描器API
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类
import com.scalar.db.exception.storage.ExecutionException; // 导入执行异常类
import com.scalar.db.io.Key; // 导入Key类，用于构建主键
import com.scalar.db.service.StorageFactory; // 导入存储工厂类
import java.io.IOException; // 导入IO异常类
import java.util.List; // 导入List集合类
import java.util.Optional; // 导入Optional容器类
import java.util.Properties; // 导入Properties配置类
import org.junit.jupiter.api.Test; // 导入JUnit5测试注解

public class JdbcDatabaseWithReservedKeywordIntegrationTest // JDBC数据库保留关键字集成测试类，用于验证JDBC存储引擎正确处理SQL保留关键字作为表名、列名等标识符的场景
    extends DistributedStorageWithReservedKeywordIntegrationTestBase { // 继承保留关键字集成测试基类，复用通用测试逻辑

  private RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略对象，用于识别不同数据库类型（MySQL、Oracle等）以便进行特定处理

  @Override // 重写父类方法，获取命名空间名称
  protected String getNamespace() { // 获取测试使用的命名空间名称
    // a reserved keyword in JDBC // 这是一个JDBC中的保留关键字
    return "between"; // 返回"between"作为命名空间名，测试JDBC能否正确处理保留关键字作为命名空间
  } // 方法结束

  @Override // 重写父类方法，获取表名
  protected String getTableName() { // 获取测试使用的表名
    // a reserved keyword in JDBC // 这是一个JDBC中的保留关键字
    return "create"; // 返回"create"作为表名，测试JDBC能否正确处理保留关键字作为表名
  } // 方法结束

  @Override // 重写父类方法，获取第一个列名
  protected String getColumnName1() { // 获取测试使用的第一个列名
    // a reserved keyword in JDBC // 这是一个JDBC中的保留关键字
    return "from"; // 返回"from"作为列名，测试JDBC能否正确处理保留关键字作为列名
  } // 方法结束

  @Override // 重写父类方法，获取第二个列名
  protected String getColumnName2() { // 获取测试使用的第二个列名
    // a reserved keyword in JDBC // 这是一个JDBC中的保留关键字
    return "to"; // 返回"to"作为列名，测试JDBC能否正确处理保留关键字作为列名
  } // 方法结束

  @Override // 重写父类方法，获取第三个列名
  protected String getColumnName3() { // 获取测试使用的第三个列名
    // a reserved keyword in JDBC // 这是一个JDBC中的保留关键字
    return "values"; // 返回"values"作为列名，测试JDBC能否正确处理保留关键字作为列名
  } // 方法结束

  @Override // 重写父类方法，获取第四个列名
  protected String getColumnName4() { // 获取测试使用的第四个列名
    // a reserved keyword in JDBC // 这是一个JDBC中的保留关键字
    return "like"; // 返回"like"作为列名，测试JDBC能否正确处理保留关键字作为列名
  } // 方法结束

  @Override // 重写父类方法，获取第五个列名
  protected String getColumnName5() { // 获取测试使用的第五个列名
    // a reserved keyword in JDBC // 这是一个JDBC中的保留关键字
    return "order"; // 返回"order"作为列名，测试JDBC能否正确处理保留关键字作为列名
  } // 方法结束

  @Override // 重写父类方法，获取数据库配置属性
  protected Properties getProperties(String testName) { // 根据测试名称获取数据库配置属性
    Properties properties = JdbcEnv.getProperties(testName); // 从JdbcEnv获取基础配置属性
    JdbcConfig config = new JdbcConfig(new DatabaseConfig(properties)); // 创建JdbcConfig配置对象
    rdbEngine = RdbEngineFactory.create(config); // 根据配置创建对应的数据库引擎策略对象
    return properties; // 返回配置属性
  } // 方法结束

  @Override // 重写父类方法，获取大数据字节数
  protected int getLargeDataSizeInBytes() { // 获取大数据测试使用的字节数大小
    if (JdbcTestUtils.isOracle(rdbEngine)) { // 如果当前数据库引擎是Oracle
      // For Oracle, the max data size for BLOB is 2000 bytes // 对于Oracle数据库，BLOB类型的最大数据大小是2000字节
      return 2000; // 返回2000字节作为Oracle的大数据大小限制
    } else { // 如果不是Oracle数据库
      return super.getLargeDataSizeInBytes(); // 调用父类方法获取默认的大数据大小
    } // 条件判断结束
  } // 方法结束

  @Test // JUnit5测试注解，标记为测试方法
  public void get_InStreamingMode_ShouldRetrieveSingleResult() throws ExecutionException { // 测试在流式模式下执行Get操作应该能检索到单个结果
    if (!JdbcTestUtils.isMysql(rdbEngine) || JdbcTestUtils.isMariaDB(rdbEngine)) { // 如果不是MySQL数据库或者是MariaDB数据库
      // MySQL is the only RDB engine that supports streaming mode // MySQL是唯一支持流式模式的关系型数据库引擎
      return; // 直接返回，跳过测试
    } // 条件判断结束

    try (DistributedStorage storage = getStorageInStreamingMode()) { // 使用try-with-resources获取流式模式的存储对象，确保资源自动关闭
      // Arrange // 准备测试数据阶段
      int pKey = 0; // 定义分区键值为0
      int cKey = 1; // 定义聚类键值为1
      int value = 2; // 定义值字段为2

      storage.put( // 执行Put操作插入数据
          Put.newBuilder() // 使用构建器模式创建Put对象
              .namespace(namespace) // 设置命名空间
              .table(getTableName()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键
              .clusteringKey(Key.ofInt(getColumnName4(), cKey)) // 设置聚类键
              .intValue(getColumnName3(), value) // 设置整数值字段
              .build()); // 构建Put对象

      // Act // 执行测试操作阶段
      Optional<Result> result = // 执行Get操作获取结果
          storage.get( // 调用存储的get方法
              Get.newBuilder() // 使用构建器模式创建Get对象
                  .namespace(namespace) // 设置命名空间
                  .table(getTableName()) // 设置表名
                  .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键
                  .clusteringKey(Key.ofInt(getColumnName4(), cKey)) // 设置聚类键
                  .build()); // 构建Get对象

      // Assert // 断言验证阶段
      assertThat(result.isPresent()).isTrue(); // 断言结果存在
      assertThat(result.get().getInt(getColumnName1())).isEqualTo(pKey); // 断言分区键值等于0
      assertThat(result.get().getInt(getColumnName4())).isEqualTo(cKey); // 断言聚类键值等于1
      assertThat(result.get().getInt(getColumnName3())).isEqualTo(value); // 断言值字段等于2
    } // try-with-resources块结束，自动关闭存储对象
  } // 测试方法结束

  @Test // JUnit5测试注解，标记为测试方法
  public void scan_InStreamingMode_ShouldRetrieveResults() throws IOException, ExecutionException { // 测试在流式模式下执行Scan操作应该能检索到多条结果
    if (!JdbcTestUtils.isMysql(rdbEngine) || JdbcTestUtils.isMariaDB(rdbEngine)) { // 如果不是MySQL数据库或者是MariaDB数据库
      // MySQL is the only RDB engine that supports streaming mode // MySQL是唯一支持流式模式的关系型数据库引擎
      return; // 直接返回，跳过测试
    } // 条件判断结束

    try (DistributedStorage storage = getStorageInStreamingMode()) { // 使用try-with-resources获取流式模式的存储对象，确保资源自动关闭
      // Arrange // 准备测试数据阶段
      int pKey = 0; // 定义分区键值为0

      storage.put( // 执行Put操作插入第一条数据
          Put.newBuilder() // 使用构建器模式创建Put对象
              .namespace(namespace) // 设置命名空间
              .table(getTableName()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键
              .clusteringKey(Key.ofInt(getColumnName4(), 0)) // 设置聚类键为0
              .intValue(getColumnName3(), 1) // 设置值为1
              .build()); // 构建Put对象
      storage.put( // 执行Put操作插入第二条数据
          Put.newBuilder() // 使用构建器模式创建Put对象
              .namespace(namespace) // 设置命名空间
              .table(getTableName()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键
              .clusteringKey(Key.ofInt(getColumnName4(), 1)) // 设置聚类键为1
              .intValue(getColumnName3(), 2) // 设置值为2
              .build()); // 构建Put对象
      storage.put( // 执行Put操作插入第三条数据
          Put.newBuilder() // 使用构建器模式创建Put对象
              .namespace(namespace) // 设置命名空间
              .table(getTableName()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键
              .clusteringKey(Key.ofInt(getColumnName4(), 2)) // 设置聚类键为2
              .intValue(getColumnName3(), 3) // 设置值为3
              .build()); // 构建Put对象

      // Act // 执行测试操作阶段
      Scanner scanner = // 执行Scan操作获取扫描器
          storage.scan( // 调用存储的scan方法
              Scan.newBuilder() // 使用构建器模式创建Scan对象
                  .namespace(namespace) // 设置命名空间
                  .table(getTableName()) // 设置表名
                  .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键
                  .build()); // 构建Scan对象
      List<Result> results = scanner.all(); // 获取所有扫描结果
      scanner.close(); // 关闭扫描器释放资源

      // Assert // 断言验证阶段
      assertThat(results).hasSize(3); // 断言结果列表大小为3
      assertThat(results.get(0).getInt(getColumnName1())).isEqualTo(pKey); // 断言第一条结果的分区键等于0
      assertThat(results.get(0).getInt(getColumnName4())).isEqualTo(0); // 断言第一条结果的聚类键等于0
      assertThat(results.get(0).getInt(getColumnName3())).isEqualTo(1); // 断言第一条结果的值等于1

      assertThat(results.get(1).getInt(getColumnName1())).isEqualTo(pKey); // 断言第二条结果的分区键等于0
      assertThat(results.get(1).getInt(getColumnName4())).isEqualTo(1); // 断言第二条结果的聚类键等于1
      assertThat(results.get(1).getInt(getColumnName3())).isEqualTo(2); // 断言第二条结果的值等于2

      assertThat(results.get(2).getInt(getColumnName1())).isEqualTo(pKey); // 断言第三条结果的分区键等于0
      assertThat(results.get(2).getInt(getColumnName4())).isEqualTo(2); // 断言第三条结果的聚类键等于2
      assertThat(results.get(2).getInt(getColumnName3())).isEqualTo(3); // 断言第三条结果的值等于3
    } // try-with-resources块结束，自动关闭存储对象
  } // 测试方法结束

  private DistributedStorage getStorageInStreamingMode() { // 获取流式模式的分布式存储对象
    Properties properties = JdbcEnv.getProperties(getTestName()); // 从JdbcEnv获取测试配置属性
    properties.setProperty(DatabaseConfig.SCAN_FETCH_SIZE, Integer.toString(Integer.MIN_VALUE)); // 设置扫描获取大小为Integer.MIN_VALUE以启用流式模式
    return StorageFactory.create(properties).getStorage(); // 创建存储工厂并返回存储对象
  } // 方法结束
} // 类定义结束