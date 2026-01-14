package com.scalar.db.api; // 定义包名，该类属于ScalarDB的API包

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于测试断言

import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类，用于处理存储操作中的错误
import com.scalar.db.io.Column; // 导入列类，表示数据库表中的列
import com.scalar.db.io.DataType; // 导入数据类型枚举，定义支持的数据类型
import com.scalar.db.io.Key; // 导入键类，用于表示分区键或聚簇键
import com.scalar.db.service.StorageFactory; // 导入存储工厂类，用于创建存储和管理员实例
import com.scalar.db.util.TestUtils; // 导入测试工具类，提供测试辅助方法
import java.io.IOException; // 导入IO异常类，处理输入输出异常
import java.util.ArrayList; // 导入ArrayList列表类，用于动态数组
import java.util.Arrays; // 导入Arrays工具类，提供数组操作方法
import java.util.Collections; // 导入Collections工具类，提供集合操作方法
import java.util.HashSet; // 导入HashSet集合类，用于存储不重复的元素
import java.util.List; // 导入List接口，表示有序集合
import java.util.Map; // 导入Map接口，表示键值对映射
import java.util.Optional; // 导入Optional类，用于可能为空的容器对象
import java.util.Properties; // 导入Properties类，用于配置属性
import java.util.Random; // 导入Random类，用于生成随机数
import java.util.Set; // 导入Set接口，表示不重复元素的集合
import java.util.stream.IntStream; // 导入IntStream类，用于整数流操作
import org.junit.jupiter.api.AfterAll; // 导入AfterAll注解，标记在所有测试后执行的方法
import org.junit.jupiter.api.BeforeAll; // 导入BeforeAll注解，标记在所有测试前执行的方法
import org.junit.jupiter.api.Test; // 导入Test注解，标记测试方法
import org.junit.jupiter.api.TestInstance; // 导入TestInstance注解，配置测试实例生命周期
import org.slf4j.Logger; // 导入SLF4J日志接口
import org.slf4j.LoggerFactory; // 导入SLF4J日志工厂类

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 设置测试实例生命周期为PER_CLASS，即每个测试类只创建一个实例
public abstract class DistributedStorageSinglePartitionKeyIntegrationTestBase { // 抽象基类，用于测试分布式存储的单分区键功能，为不同存储实现提供统一的集成测试框架
  private static final Logger logger = // 声明日志记录器，用于记录测试过程中的信息和错误
      LoggerFactory.getLogger(DistributedStorageSinglePartitionKeyIntegrationTestBase.class); // 通过日志工厂获取当前类的日志记录器实例

  private static final String TEST_NAME = "storage_single_pkey"; // 定义测试名称常量，用于标识本次测试
  private static final String NAMESPACE = "int_test_" + TEST_NAME; // 定义命名空间常量，用于测试表的命名空间
  private static final String PARTITION_KEY = "pkey"; // 定义分区键列名常量
  private static final String COL_NAME = "col"; // 定义普通列名常量

  private static final int PARTITION_KEY_NUM = 5; // 定义分区键数量常量，用于测试时生成的记录数

  private static final Random random = new Random(); // 创建随机数生成器实例，用于生成测试数据

  private DistributedStorageAdmin admin; // 声明分布式存储管理员实例，用于创建和删除表、命名空间等元数据操作
  private DistributedStorage storage; // 声明分布式存储实例，用于执行CRUD操作
  private String namespace; // 声明命名空间变量，存储实际使用的命名空间
  private List<DataType> partitionKeyTypes; // 声明分区键类型列表，存储要测试的所有数据类型

  private long seed; // 声明随机种子变量，用于记录测试中使用的随机种子，便于复现问题

  @BeforeAll // 标注在所有测试方法执行前运行的方法
  public void beforeAll() throws Exception { // 测试初始化方法，在所有测试开始前执行，设置测试环境
    initialize(TEST_NAME); // 调用初始化方法，由子类实现具体的初始化逻辑
    StorageFactory factory = StorageFactory.create(getProperties(TEST_NAME)); // 通过配置属性创建存储工厂
    admin = factory.getStorageAdmin(); // 从工厂获取存储管理员实例，用于管理数据库元数据
    namespace = getNamespace(); // 获取实际的命名空间名称
    partitionKeyTypes = getPartitionKeyTypes(); // 获取要测试的分区键数据类型列表
    createTables(); // 创建测试所需的表结构
    storage = factory.getStorage(); // 从工厂获取存储实例，用于执行数据操作
    seed = System.currentTimeMillis(); // 使用当前时间戳作为随机种子
    System.out.println("The seed used in the single partition key integration test is " + seed); // 输出随机种子，便于问题复现
  }

  protected void initialize(String testName) throws Exception {} // 初始化方法，由子类重写以实现特定的初始化逻辑，默认为空实现

  protected abstract Properties getProperties(String testName); // 抽象方法，由子类实现以返回测试所需的配置属性

  protected String getNamespace() { // 获取命名空间的方法，返回默认的测试命名空间
    return NAMESPACE; // 返回预定义的命名空间常量
  }

  protected List<DataType> getPartitionKeyTypes() { // 获取分区键类型列表的方法，返回所有支持的数据类型
    return Arrays.asList(DataType.values()); // 返回DataType枚举中的所有值
  }

  private void createTables() throws ExecutionException { // 创建测试表的方法，为每种分区键类型创建对应的表
    Map<String, String> options = getCreationOptions(); // 获取表创建选项，由子类可自定义
    admin.createNamespace(namespace, true, options); // 创建命名空间，true表示如果已存在则不报错
    for (DataType partitionKeyType : partitionKeyTypes) { // 遍历所有要测试的分区键类型
      createTable(partitionKeyType, options); // 为每种数据类型创建一个测试表
    }
  }

  protected Map<String, String> getCreationOptions() { // 获取表创建选项的方法，默认返回空选项
    return Collections.emptyMap(); // 返回空的不可变Map，表示使用默认创建选项
  }

  private void createTable(DataType partitionKeyType, Map<String, String> options) // 创建单个表的方法，根据指定的分区键类型和选项创建表
      throws ExecutionException { // 可能抛出存储执行异常
    admin.createTable( // 调用管理员创建表
        namespace, // 指定命名空间
        getTableName(partitionKeyType), // 根据数据类型生成表名
        TableMetadata.newBuilder() // 开始构建表元数据
            .addColumn(PARTITION_KEY, partitionKeyType) // 添加分区键列及其数据类型
            .addColumn(COL_NAME, DataType.INT) // 添加普通列，类型为INT
            .addPartitionKey(PARTITION_KEY) // 设置分区键列
            .build(), // 完成表元数据构建
        true, // true表示如果表已存在则不报错
        options); // 传入表创建选项
  }

  @AfterAll // 标注在所有测试方法执行后运行的方法
  public void afterAll() throws Exception { // 测试清理方法，在所有测试结束后执行，清理测试环境
    try { // 捕获可能发生的异常
      dropTables(); // 删除所有测试表
    } catch (Exception e) { // 捕获删除表时的异常
      logger.warn("Failed to drop tables", e); // 记录警告日志
    }

    try { // 捕获可能发生的异常
      if (admin != null) { // 检查管理员实例是否不为空
        admin.close(); // 关闭管理员连接，释放资源
      }
    } catch (Exception e) { // 捕获关闭管理员时的异常
      logger.warn("Failed to close admin", e); // 记录警告日志
    }

    try { // 捕获可能发生的异常
      if (storage != null) { // 检查存储实例是否不为空
        storage.close(); // 关闭存储连接，释放资源
      }
    } catch (Exception e) { // 捕获关闭存储时的异常
      logger.warn("Failed to close storage", e); // 记录警告日志
    }
  }

  private void dropTables() throws ExecutionException { // 删除所有测试表的方法
    for (DataType partitionKeyType : partitionKeyTypes) { // 遍历所有分区键类型
      admin.dropTable(namespace, getTableName(partitionKeyType)); // 删除对应数据类型的表
    }

    admin.dropNamespace(namespace); // 删除整个命名空间
  }

  private void truncateTable(DataType partitionKeyType) throws ExecutionException { // 清空指定表数据的方法
    admin.truncateTable(namespace, getTableName(partitionKeyType)); // 调用管理员清空表数据，保留表结构
  }

  private String getTableName(DataType partitionKeyType) { // 根据分区键类型生成表名的方法
    return partitionKeyType.toString(); // 将数据类型枚举值转为字符串作为表名
  }

  @Test // 标记为测试方法
  public void getAndScanAndDelete_ShouldBehaveCorrectly() throws ExecutionException, IOException { // 测试Get、Scan和Delete操作是否正常工作的综合测试方法
    for (DataType partitionKeyType : partitionKeyTypes) { // 遍历所有要测试的分区键类型
      random.setSeed(seed); // 使用相同的随机种子，确保每次测试的数据一致

      truncateTable(partitionKeyType); // 清空当前类型的表，确保测试环境干净
      List<Column<?>> partitionKeyValues = prepareRecords(partitionKeyType); // 准备测试记录，返回分区键值列表

      String description = description(partitionKeyType); // 生成测试描述信息，用于断言失败时显示

      // for get // 开始测试Get操作
      for (Column<?> partitionKeyValue : partitionKeyValues) { // 遍历每个分区键值
        // Arrange // 准备阶段
        Get get = prepareGet(partitionKeyType, partitionKeyValue); // 准备Get操作对象

        // Act // 执行阶段
        Optional<Result> optResult = storage.get(get); // 执行Get操作，返回可能包含结果的Optional对象

        // Assert // 断言阶段
        assertThat(optResult).describedAs(description).isPresent(); // 断言结果存在
        Result result = optResult.get(); // 从Optional中获取结果对象
        assertThat(result.contains(PARTITION_KEY)).describedAs(description).isTrue(); // 断言结果包含分区键列
        assertThat(result.getColumns().get(PARTITION_KEY)) // 断言分区键的值与预期一致
            .describedAs(description)
            .isEqualTo(partitionKeyValue);
        assertThat(result.contains(COL_NAME)).describedAs(description).isTrue(); // 断言结果包含普通列
        assertThat(result.getInt(COL_NAME)).describedAs(description).isEqualTo(1); // 断言普通列的值为1
      }

      // for scan // 开始测试Scan操作
      for (Column<?> partitionKeyValue : partitionKeyValues) { // 遍历每个分区键值
        // Arrange // 准备阶段
        Scan scan = prepareScan(partitionKeyType, partitionKeyValue); // 准备Scan操作对象

        // Act Assert // 执行和断言阶段
        try (Scanner scanner = storage.scan(scan)) { // 执行Scan操作，使用try-with-resources确保Scanner正确关闭
          Optional<Result> optResult = scanner.one(); // 获取扫描结果的第一条记录

          assertThat(optResult).describedAs(description).isPresent(); // 断言结果存在
          Result result = optResult.get(); // 从Optional中获取结果对象
          assertThat(result.contains(PARTITION_KEY)).describedAs(description).isTrue(); // 断言结果包含分区键列
          assertThat(result.getColumns().get(PARTITION_KEY)) // 断言分区键的值与预期一致
              .describedAs(description)
              .isEqualTo(partitionKeyValue);
          assertThat(result.contains(COL_NAME)).describedAs(description).isTrue(); // 断言结果包含普通列
          assertThat(result.getInt(COL_NAME)).describedAs(description).isEqualTo(1); // 断言普通列的值为1

          assertThat(scanner.one()).isNotPresent(); // 断言没有更多记录
        }
      }

      // for delete // 开始测试Delete操作
      for (Column<?> partitionKeyValue : partitionKeyValues) { // 遍历每个分区键值
        // Arrange // 准备阶段
        Delete delete = prepareDelete(partitionKeyType, partitionKeyValue); // 准备Delete操作对象

        // Act // 执行阶段
        storage.delete(delete); // 执行Delete操作，删除记录

        // Assert // 断言阶段
        Optional<Result> result = storage.get(prepareGet(partitionKeyType, partitionKeyValue)); // 再次尝试获取已删除的记录
        assertThat(result).describedAs(description).isNotPresent(); // 断言记录不存在
      }
    }
  }

  private List<Column<?>> prepareRecords(DataType partitionKeyType) throws ExecutionException { // 准备测试记录的方法，生成并插入测试数据
    List<Column<?>> ret = new ArrayList<>(); // 创建返回列表，用于存储分区键值
    List<Put> puts = new ArrayList<>(); // 创建Put操作列表，用于批量插入数据

    if (partitionKeyType == DataType.BOOLEAN) { // 如果数据类型是布尔型
      TestUtils.booleanColumns(PARTITION_KEY) // 使用测试工具生成所有布尔类型的列值
          .forEach( // 遍历每个布尔值
              partitionKeyValue -> { // 对每个布尔值执行
                ret.add(partitionKeyValue); // 将布尔值添加到返回列表
                puts.add(preparePut(partitionKeyType, partitionKeyValue)); // 准备Put操作并添加到列表
              });
    } else { // 对于其他数据类型
      Set<Column<?>> valueSet = new HashSet<>(); // 创建集合用于去重，确保生成的分区键值不重复

      // Add min and max partition key values // 添加最小和最大分区键值
      Arrays.asList( // 创建包含最小和最大值的列表
              getColumnWithMinValue(PARTITION_KEY, partitionKeyType), // 获取该类型的最小值
              getColumnWithMaxValue(PARTITION_KEY, partitionKeyType)) // 获取该类型的最大值
          .forEach( // 遍历这两个极值
              partitionKeyValue -> { // 对每个极值执行
                valueSet.add(partitionKeyValue); // 添加到去重集合
                ret.add(partitionKeyValue); // 添加到返回列表
                puts.add(preparePut(partitionKeyType, partitionKeyValue)); // 准备Put操作并添加到列表
              });

      IntStream.range(0, PARTITION_KEY_NUM - 2) // 生成剩余数量的随机值（已添加2个极值）
          .forEach( // 遍历每个需要生成的随机值
              i -> { // 对每个索引执行
                Column<?> partitionKeyValue; // 声明分区键值变量
                while (true) { // 无限循环，直到生成不重复的值
                  partitionKeyValue = // 生成随机分区键值
                      getColumnWithRandomValue(random, PARTITION_KEY, partitionKeyType); // 使用随机数生成器创建随机值
                  // reject duplication // 拒绝重复值
                  if (!valueSet.contains(partitionKeyValue)) { // 检查值是否已存在
                    valueSet.add(partitionKeyValue); // 添加到去重集合
                    break; // 跳出循环
                  }
                }

                ret.add(partitionKeyValue); // 添加到返回列表
                puts.add(preparePut(partitionKeyType, partitionKeyValue)); // 准备Put操作并添加到列表
              });
    }
    try { // 捕获可能发生的异常
      for (Put put : puts) { // 遍历所有Put操作
        storage.put(put); // 执行Put操作，插入数据
      }
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException("Put data to database failed", e); // 抛出新的执行异常，包装原始异常
    }
    return ret; // 返回分区键值列表
  }

  private Put preparePut(DataType partitionKeyType, Column<?> partitionKeyValue) { // 准备Put操作对象的方法
    return Put.newBuilder() // 开始构建Put操作
        .namespace(namespace) // 设置命名空间
        .table(getTableName(partitionKeyType)) // 设置表名
        .partitionKey(Key.newBuilder().add(partitionKeyValue).build()) // 设置分区键
        .intValue(COL_NAME, 1) // 设置普通列的值为1
        .build(); // 完成Put操作构建
  }

  private Get prepareGet(DataType partitionKeyType, Column<?> partitionKeyValue) { // 准备Get操作对象的方法
    return Get.newBuilder() // 开始构建Get操作
        .namespace(namespace) // 设置命名空间
        .table(getTableName(partitionKeyType)) // 设置表名
        .partitionKey(Key.newBuilder().add(partitionKeyValue).build()) // 设置分区键
        .build(); // 完成Get操作构建
  }

  private Scan prepareScan(DataType partitionKeyType, Column<?> partitionKeyValue) { // 准备Scan操作对象的方法
    return Scan.newBuilder() // 开始构建Scan操作
        .namespace(namespace) // 设置命名空间
        .table(getTableName(partitionKeyType)) // 设置表名
        .partitionKey(Key.newBuilder().add(partitionKeyValue).build()) // 设置分区键
        .build(); // 完成Scan操作构建
  }

  private Delete prepareDelete(DataType partitionKeyType, Column<?> partitionKeyValue) { // 准备Delete操作对象的方法
    return Delete.newBuilder() // 开始构建Delete操作
        .namespace(namespace) // 设置命名空间
        .table(getTableName(partitionKeyType)) // 设置表名
        .partitionKey(Key.newBuilder().add(partitionKeyValue).build()) // 设置分区键
        .build(); // 完成Delete操作构建
  }

  private String description(DataType partitionKeyType) { // 生成测试描述信息的方法
    return String.format("failed with partitionKeyType: %s", partitionKeyType); // 返回格式化的描述字符串，包含分区键类型信息
  }

  protected Column<?> getColumnWithRandomValue( // 生成具有随机值的列的方法
      Random random, String columnName, DataType dataType) { // 参数：随机数生成器、列名、数据类型
    return TestUtils.getColumnWithRandomValue(random, columnName, dataType); // 委托给TestUtils工具类生成随机值列
  }

  protected Column<?> getColumnWithMinValue(String columnName, DataType dataType) { // 生成具有最小值的列的方法
    return TestUtils.getColumnWithMinValue(columnName, dataType); // 委托给TestUtils工具类生成最小值列
  }

  protected Column<?> getColumnWithMaxValue(String columnName, DataType dataType) { // 生成具有最大值的列的方法
    return TestUtils.getColumnWithMaxValue(columnName, dataType); // 委托给TestUtils工具类生成最大值列
  }
}