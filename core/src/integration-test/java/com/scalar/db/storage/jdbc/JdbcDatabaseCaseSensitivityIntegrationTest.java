package com.scalar.db.storage.jdbc; // 定义包路径，该类属于JDBC存储模块的集成测试包

import static org.assertj.core.api.Assertions.assertThat; // 静态导入AssertJ断言库的assertThat方法，用于编写测试断言

import com.scalar.db.api.DistributedStorage; // 导入分布式存储接口，定义了分布式存储的基本操作
import com.scalar.db.api.DistributedStorageCaseSensitivityIntegrationTestBase; // 导入分布式存储大小写敏感集成测试基类，提供测试基础设施
import com.scalar.db.api.Get; // 导入Get操作类，用于执行单条记录的读取操作
import com.scalar.db.api.Put; // 导入Put操作类，用于执行单条记录的写入操作
import com.scalar.db.api.Result; // 导入Result类，表示查询操作的返回结果
import com.scalar.db.api.Scan; // 导入Scan操作类，用于执行范围扫描查询操作
import com.scalar.db.api.Scanner; // 导入Scanner接口，用于遍历扫描结果集
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类，用于解析和管理数据库连接配置
import com.scalar.db.exception.storage.ExecutionException; // 导入执行异常类，表示存储操作执行过程中的错误
import com.scalar.db.io.Key; // 导入Key类，用于表示数据库表的主键（分区键和聚簇键）
import com.scalar.db.service.StorageFactory; // 导入存储工厂类，用于创建DistributedStorage实例
import java.io.IOException; // 导入IO异常类，用于处理输入输出操作中的异常
import java.util.List; // 导入List接口，用于存储结果集合
import java.util.Optional; // 导入Optional类，用于包装可能为空的返回值
import java.util.Properties; // 导入Properties类，用于存储和管理配置属性
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，用于标记测试方法

public class JdbcDatabaseCaseSensitivityIntegrationTest // JDBC数据库大小写敏感集成测试类，用于验证JDBC存储实现在不同数据库引擎中对大小写的处理是否正确
    extends DistributedStorageCaseSensitivityIntegrationTestBase { // 继承分布式存储大小写敏感集成测试基类，复用基础测试逻辑

  private RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略对象，用于识别和适配不同的数据库类型（如MySQL、Oracle等）

  @Override // 重写父类方法注解，表示该方法覆盖了父类的实现
  protected Properties getProperties(String testName) { // 获取测试配置属性方法，用于初始化测试所需的数据库连接配置，testName参数表示当前测试方法的名称
    Properties properties = JdbcEnv.getProperties(testName); // 从JDBC环境配置中获取指定测试的属性配置
    JdbcConfig config = new JdbcConfig(new DatabaseConfig(properties)); // 使用属性配置创建JDBC配置对象，用于解析数据库连接参数
    rdbEngine = RdbEngineFactory.create(config); // 根据JDBC配置创建对应的数据库引擎策略对象，用于适配不同数据库的特性
    return properties; // 返回配置属性对象，供测试基础设施使用
  }

  @Override // 重写父类方法注解，表示该方法覆盖了父类的实现
  protected int getLargeDataSizeInBytes() { // 获取大数据测试大小字节数方法，用于确定测试中使用的最大数据尺寸
    if (JdbcTestUtils.isOracle(rdbEngine)) { // 判断当前数据库引擎是否为Oracle数据库
      // For Oracle, the max data size for BLOB is 2000 bytes // Oracle数据库的BLOB类型最大支持2000字节
      return 2000; // 返回Oracle数据库支持的最大数据大小2000字节
    } else { // 如果不是Oracle数据库
      return super.getLargeDataSizeInBytes(); // 调用父类方法获取默认的大数据大小
    }
  }

  @Test // 标记为JUnit测试方法，用于测试在流式模式下的Get操作是否能正确检索单条结果
  public void get_InStreamingMode_ShouldRetrieveSingleResult() throws ExecutionException { // 测试方法：在流式模式下执行Get操作应能检索单条结果，可能抛出执行异常
    if (!JdbcTestUtils.isMysql(rdbEngine) || JdbcTestUtils.isMariaDB(rdbEngine)) { // 判断当前数据库是否不是MySQL或者是MariaDB
      // MySQL is the only RDB engine that supports streaming mode // MySQL是唯一支持流式模式的关系型数据库引擎
      return; // 如果不是MySQL数据库，则跳过该测试
    }

    try (DistributedStorage storage = getStorageInStreamingMode()) { // 使用try-with-resources创建流式模式的分布式存储对象，确保资源自动释放
      // Arrange // 准备测试数据阶段
      int pKey = 0; // 定义分区键的值为0
      int cKey = 1; // 定义聚簇键的值为1
      int value = 2; // 定义数据列的值为2

      storage.put( // 执行Put操作写入测试数据
          Put.newBuilder() // 创建Put操作构建器
              .namespace(namespace) // 设置命名空间
              .table(getTableName()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键，使用第一个列名和pKey值
              .clusteringKey(Key.ofInt(getColumnName4(), cKey)) // 设置聚簇键，使用第四个列名和cKey值
              .intValue(getColumnName3(), value) // 设置整数值列，使用第三个列名和value值
              .build()); // 构建Put操作对象并执行

      // Act // 执行被测试的操作阶段
      Optional<Result> result = // 执行Get操作获取结果，返回Optional包装的Result对象
          storage.get( // 调用存储对象的get方法
              Get.newBuilder() // 创建Get操作构建器
                  .namespace(namespace) // 设置命名空间
                  .table(getTableName()) // 设置表名
                  .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键，使用第一个列名和pKey值
                  .clusteringKey(Key.ofInt(getColumnName4(), cKey)) // 设置聚簇键，使用第四个列名和cKey值
                  .build()); // 构建Get操作对象并执行

      // Assert // 验证测试结果阶段
      assertThat(result.isPresent()).isTrue(); // 断言结果存在，即Optional不为空
      assertThat(result.get().getInt(getColumnName1())).isEqualTo(pKey); // 断言返回结果中第一个列的值等于pKey
      assertThat(result.get().getInt(getColumnName4())).isEqualTo(cKey); // 断言返回结果中第四个列的值等于cKey
      assertThat(result.get().getInt(getColumnName3())).isEqualTo(value); // 断言返回结果中第三个列的值等于value
    } // try-with-resources自动关闭storage资源
  }

  @Test // 标记为JUnit测试方法，用于测试在流式模式下的Scan操作是否能正确检索多条结果
  public void scan_InStreamingMode_ShouldRetrieveResults() throws IOException, ExecutionException { // 测试方法：在流式模式下执行Scan操作应能检索结果集，可能抛出IO异常或执行异常
    if (!JdbcTestUtils.isMysql(rdbEngine) || JdbcTestUtils.isMariaDB(rdbEngine)) { // 判断当前数据库是否不是MySQL或者是MariaDB
      // MySQL is the only RDB engine that supports streaming mode // MySQL是唯一支持流式模式的关系型数据库引擎
      return; // 如果不是MySQL数据库，则跳过该测试
    }

    try (DistributedStorage storage = getStorageInStreamingMode()) { // 使用try-with-resources创建流式模式的分布式存储对象，确保资源自动释放
      // Arrange // 准备测试数据阶段
      int pKey = 0; // 定义分区键的值为0

      storage.put( // 执行第一次Put操作写入第一条测试数据
          Put.newBuilder() // 创建Put操作构建器
              .namespace(namespace) // 设置命名空间
              .table(getTableName()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键，使用第一个列名和pKey值
              .clusteringKey(Key.ofInt(getColumnName4(), 0)) // 设置聚簇键，使用第四个列名和值0
              .intValue(getColumnName3(), 1) // 设置整数值列，使用第三个列名和值1
              .build()); // 构建Put操作对象并执行
      storage.put( // 执行第二次Put操作写入第二条测试数据
          Put.newBuilder() // 创建Put操作构建器
              .namespace(namespace) // 设置命名空间
              .table(getTableName()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键，使用第一个列名和pKey值
              .clusteringKey(Key.ofInt(getColumnName4(), 1)) // 设置聚簇键，使用第四个列名和值1
              .intValue(getColumnName3(), 2) // 设置整数值列，使用第三个列名和值2
              .build()); // 构建Put操作对象并执行
      storage.put( // 执行第三次Put操作写入第三条测试数据
          Put.newBuilder() // 创建Put操作构建器
              .namespace(namespace) // 设置命名空间
              .table(getTableName()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键，使用第一个列名和pKey值
              .clusteringKey(Key.ofInt(getColumnName4(), 2)) // 设置聚簇键，使用第四个列名和值2
              .intValue(getColumnName3(), 3) // 设置整数值列，使用第三个列名和值3
              .build()); // 构建Put操作对象并执行

      // Act // 执行被测试的操作阶段
      Scanner scanner = // 执行Scan操作获取扫描器对象
          storage.scan( // 调用存储对象的scan方法
              Scan.newBuilder() // 创建Scan操作构建器
                  .namespace(namespace) // 设置命名空间
                  .table(getTableName()) // 设置表名
                  .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键，使用第一个列名和pKey值
                  .build()); // 构建Scan操作对象并执行
      List<Result> results = scanner.all(); // 从扫描器中获取所有结果并转换为List
      scanner.close(); // 关闭扫描器释放资源

      // Assert // 验证测试结果阶段
      assertThat(results).hasSize(3); // 断言结果列表包含3条记录
      assertThat(results.get(0).getInt(getColumnName1())).isEqualTo(pKey); // 断言第一条记录的第一个列值等于pKey
      assertThat(results.get(0).getInt(getColumnName4())).isEqualTo(0); // 断言第一条记录的第四个列值等于0
      assertThat(results.get(0).getInt(getColumnName3())).isEqualTo(1); // 断言第一条记录的第三个列值等于1

      assertThat(results.get(1).getInt(getColumnName1())).isEqualTo(pKey); // 断言第二条记录的第一个列值等于pKey
      assertThat(results.get(1).getInt(getColumnName4())).isEqualTo(1); // 断言第二条记录的第四个列值等于1
      assertThat(results.get(1).getInt(getColumnName3())).isEqualTo(2); // 断言第二条记录的第三个列值等于2

      assertThat(results.get(2).getInt(getColumnName1())).isEqualTo(pKey); // 断言第三条记录的第一个列值等于pKey
      assertThat(results.get(2).getInt(getColumnName4())).isEqualTo(2); // 断言第三条记录的第四个列值等于2
      assertThat(results.get(2).getInt(getColumnName3())).isEqualTo(3); // 断言第三条记录的第三个列值等于3
    } // try-with-resources自动关闭storage资源
  }

  private DistributedStorage getStorageInStreamingMode() { // 获取流式模式的分布式存储对象私有方法，用于创建支持流式读取的存储实例
    Properties properties = JdbcEnv.getProperties(getTestName()); // 从JDBC环境配置中获取当前测试的属性配置
    properties.setProperty(DatabaseConfig.SCAN_FETCH_SIZE, Integer.toString(Integer.MIN_VALUE)); // 设置扫描获取大小为Integer.MIN_VALUE，启用流式模式
    return StorageFactory.create(properties).getStorage(); // 使用配置创建存储工厂并获取分布式存储对象
  } // 方法结束
} // 类定义结束
