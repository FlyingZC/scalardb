package com.scalar.db.storage.jdbc; // JDBC存储集成测试包

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法

import com.scalar.db.api.DistributedStorage; // 导入分布式存储接口
import com.scalar.db.api.DistributedStorageIntegrationTestBase; // 导入分布式存储集成测试基类
import com.scalar.db.api.Get; // 导入Get操作API
import com.scalar.db.api.Put; // 导入Put操作API
import com.scalar.db.api.Result; // 导入结果对象API
import com.scalar.db.api.Scan; // 导入Scan操作API
import com.scalar.db.api.Scanner; // 导入扫描器API
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类
import com.scalar.db.io.Key; // 导入Key构建工具类
import com.scalar.db.service.StorageFactory; // 导入存储工厂类
import java.io.IOException; // 导入IO异常类
import java.util.List; // 导入List集合类
import java.util.Optional; // 导入Optional容器类
import java.util.Properties; // 导入Properties配置类
import org.junit.jupiter.api.Test; // 导入JUnit5测试注解

public class JdbcDatabaseIntegrationTest extends DistributedStorageIntegrationTestBase { // JDBC数据库集成测试类，继承自分布式存储集成测试基类，用于测试JDBC存储的具体实现功能

  private RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略对象，用于根据不同数据库引擎执行特定的操作逻辑

  @Override // 重写父类方法
  protected Properties getProperties(String testName) { // 获取测试属性配置方法，根据测试名称生成对应的数据库连接配置
    Properties properties = JdbcEnv.getProperties(testName); // 从JdbcEnv环境获取指定测试名称的属性配置
    JdbcConfig config = new JdbcConfig(new DatabaseConfig(properties)); // 使用属性配置创建JdbcConfig配置对象
    rdbEngine = RdbEngineFactory.create(config); // 根据JdbcConfig创建对应的关系型数据库引擎策略实例
    return JdbcEnv.getProperties(testName); // 返回获取到的测试属性配置
  }

  @Override // 重写父类方法
  protected int getLargeDataSizeInBytes() { // 获取大数据尺寸（字节）方法，用于测试大容量数据处理能力
    if (JdbcTestUtils.isOracle(rdbEngine)) { // 判断当前数据库引擎是否为Oracle
      // For Oracle, the max data size for BLOB is 2000 bytes // 对于Oracle数据库，BLOB类型的最大数据大小限制为2000字节
      return 2000; // 返回Oracle数据库的BLOB最大尺寸2000字节
    } else { // 如果不是Oracle数据库
      return super.getLargeDataSizeInBytes(); // 调用父类方法获取默认的大数据尺寸
    }
  }

  @Test // 标注为JUnit测试方法
  public void get_InStreamingMode_ShouldRetrieveSingleResult() throws ExecutionException { // 测试在流式模式下执行Get操作应能检索单条结果的方法
    if (!JdbcTestUtils.isMysql(rdbEngine) || JdbcTestUtils.isMariaDB(rdbEngine)) { // 判断如果不是MySQL或者是MariaDB数据库
      // MySQL is the only RDB engine that supports streaming mode // MySQL是唯一支持流式模式的关系型数据库引擎
      return; // 直接返回，跳过该测试
    }

    try (DistributedStorage storage = getStorageInStreamingMode()) { // 使用try-with-resources获取流式模式的分布式存储实例，确保资源自动关闭
      // Arrange // 准备测试数据阶段
      int pKey = 0; // 定义分区键值为0
      int cKey = 1; // 定义聚类键值为1
      int value = 2; // 定义数据值为2

      storage.put( // 执行Put操作插入测试数据
          Put.newBuilder() // 使用构建器模式创建Put操作
              .namespace(namespace) // 设置命名空间
              .table(getTableName()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键，使用第一个列名和分区键值
              .clusteringKey(Key.ofInt(getColumnName4(), cKey)) // 设置聚类键，使用第四个列名和聚类键值
              .intValue(getColumnName3(), value) // 设置整数值，使用第三个列名和值
              .build()); // 构建Put操作对象并执行

      // Act // 执行测试操作阶段
      Optional<Result> result = // 定义可选结果对象用于接收查询结果
          storage.get( // 执行Get操作获取数据
              Get.newBuilder() // 使用构建器模式创建Get操作
                  .namespace(namespace) // 设置命名空间
                  .table(getTableName()) // 设置表名
                  .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键，使用第一个列名和分区键值
                  .clusteringKey(Key.ofInt(getColumnName4(), cKey)) // 设置聚类键，使用第四个列名和聚类键值
                  .build()); // 构建Get操作对象并执行

      // Assert // 断言验证结果阶段
      assertThat(result.isPresent()).isTrue(); // 断言结果对象存在，即查询到了数据
      assertThat(result.get().getInt(getColumnName1())).isEqualTo(pKey); // 断言结果中第一个列的值等于分区键值
      assertThat(result.get().getInt(getColumnName4())).isEqualTo(cKey); // 断言结果中第四个列的值等于聚类键值
      assertThat(result.get().getInt(getColumnName3())).isEqualTo(value); // 断言结果中第三个列的值等于数据值
    } // try-with-resources自动关闭storage资源
  }

  @Test // 标注为JUnit测试方法
  public void scan_InStreamingMode_ShouldRetrieveResults() throws IOException, ExecutionException { // 测试在流式模式下执行Scan操作应能检索多条结果的方法
    if (!JdbcTestUtils.isMysql(rdbEngine) || JdbcTestUtils.isMariaDB(rdbEngine)) { // 判断如果不是MySQL或者是MariaDB数据库
      // MySQL is the only RDB engine that supports streaming mode // MySQL是唯一支持流式模式的关系型数据库引擎
      return; // 直接返回，跳过该测试
    }

    try (DistributedStorage storage = getStorageInStreamingMode()) { // 使用try-with-resources获取流式模式的分布式存储实例，确保资源自动关闭
      // Arrange // 准备测试数据阶段
      int pKey = 0; // 定义分区键值为0

      storage.put( // 执行第一次Put操作插入测试数据
          Put.newBuilder() // 使用构建器模式创建Put操作
              .namespace(namespace) // 设置命名空间
              .table(getTableName()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键，使用第一个列名和分区键值
              .clusteringKey(Key.ofInt(getColumnName4(), 0)) // 设置聚类键，使用第四个列名和值0
              .intValue(getColumnName3(), 1) // 设置整数值为1，使用第三个列名
              .build()); // 构建Put操作对象并执行
      storage.put( // 执行第二次Put操作插入测试数据
          Put.newBuilder() // 使用构建器模式创建Put操作
              .namespace(namespace) // 设置命名空间
              .table(getTableName()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键，使用第一个列名和分区键值
              .clusteringKey(Key.ofInt(getColumnName4(), 1)) // 设置聚类键，使用第四个列名和值1
              .intValue(getColumnName3(), 2) // 设置整数值为2，使用第三个列名
              .build()); // 构建Put操作对象并执行
      storage.put( // 执行第三次Put操作插入测试数据
          Put.newBuilder() // 使用构建器模式创建Put操作
              .namespace(namespace) // 设置命名空间
              .table(getTableName()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键，使用第一个列名和分区键值
              .clusteringKey(Key.ofInt(getColumnName4(), 2)) // 设置聚类键，使用第四个列名和值2
              .intValue(getColumnName3(), 3) // 设置整数值为3，使用第三个列名
              .build()); // 构建Put操作对象并执行

      // Act // 执行测试操作阶段
      Scanner scanner = // 定义扫描器对象用于执行扫描操作
          storage.scan( // 执行Scan操作扫描数据
              Scan.newBuilder() // 使用构建器模式创建Scan操作
                  .namespace(namespace) // 设置命名空间
                  .table(getTableName()) // 设置表名
                  .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键，使用第一个列名和分区键值
                  .build()); // 构建Scan操作对象并执行
      List<Result> results = scanner.all(); // 从扫描器获取所有扫描结果到列表中
      scanner.close(); // 显式关闭扫描器释放资源

      // Assert // 断言验证结果阶段
      assertThat(results).hasSize(3); // 断言结果列表大小为3，即扫描到了3条数据
      assertThat(results.get(0).getInt(getColumnName1())).isEqualTo(pKey); // 断言第一条结果的第一个列值等于分区键值
      assertThat(results.get(0).getInt(getColumnName4())).isEqualTo(0); // 断言第一条结果的第四个列值等于0
      assertThat(results.get(0).getInt(getColumnName3())).isEqualTo(1); // 断言第一条结果的第三个列值等于1

      assertThat(results.get(1).getInt(getColumnName1())).isEqualTo(pKey); // 断言第二条结果的第一个列值等于分区键值
      assertThat(results.get(1).getInt(getColumnName4())).isEqualTo(1); // 断言第二条结果的第四个列值等于1
      assertThat(results.get(1).getInt(getColumnName3())).isEqualTo(2); // 断言第二条结果的第三个列值等于2

      assertThat(results.get(2).getInt(getColumnName1())).isEqualTo(pKey); // 断言第三条结果的第一个列值等于分区键值
      assertThat(results.get(2).getInt(getColumnName4())).isEqualTo(2); // 断言第三条结果的第四个列值等于2
      assertThat(results.get(2).getInt(getColumnName3())).isEqualTo(3); // 断言第三条结果的第三个列值等于3
    } // try-with-resources自动关闭storage资源
  }

  private DistributedStorage getStorageInStreamingMode() { // 获取流式模式的分布式存储实例的私有辅助方法
    Properties properties = JdbcEnv.getProperties(getTestName()); // 从JdbcEnv环境获取当前测试名称的属性配置
    properties.setProperty(DatabaseConfig.SCAN_FETCH_SIZE, Integer.toString(Integer.MIN_VALUE)); // 设置扫描获取大小为Integer.MIN_VALUE以启用流式模式
    return StorageFactory.create(properties).getStorage(); // 使用属性配置创建存储工厂并返回分布式存储实例
  }
} // 类结束
