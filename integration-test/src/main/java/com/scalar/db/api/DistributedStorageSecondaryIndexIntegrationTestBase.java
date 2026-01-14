package com.scalar.db.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.common.collect.Sets;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.Column;
import com.scalar.db.io.DataType;
import com.scalar.db.io.Key;
import com.scalar.db.service.StorageFactory;
import com.scalar.db.util.TestUtils;
import java.io.IOException;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 设置测试实例生命周期为PER_CLASS,确保测试方法之间共享同一个测试实例
public abstract class DistributedStorageSecondaryIndexIntegrationTestBase { // 分布式存储二级索引集成测试基类,用于测试不同存储实现的二级索引功能
  private static final Logger logger = // 日志记录器,用于记录测试过程中的警告和错误信息
      LoggerFactory.getLogger(DistributedStorageSecondaryIndexIntegrationTestBase.class);

  private static final String TEST_NAME = "storage_secondary_idx"; // 测试名称标识符,用于区分不同的测试套件
  private static final String NAMESPACE = "int_test_" + TEST_NAME; // 测试命名空间名称,用于隔离测试数据
  private static final String PARTITION_KEY = "pkey"; // 分区键列名,用于定义表的分区策略
  private static final String INDEX_COL_NAME = "idx_col"; // 二级索引列名,用于创建索引的列
  private static final String COL_NAME = "col"; // 普通列名,用于存储额外的数据

  private static final int ATTEMPT_COUNT = 50; // 每个测试用例的重试次数,用于验证索引的稳定性
  private static final int DATA_NUM = 10; // 每次测试准备的数据记录数量

  private static final Random random = new Random(); // 随机数生成器,用于生成测试数据

  private DistributedStorageAdmin admin; // 分布式存储管理接口,用于创建和删除表结构
  private DistributedStorage storage; // 分布式存储接口,用于执行数据读写操作
  private String namespace; // 当前测试使用的命名空间
  private Set<DataType> secondaryIndexTypes; // 支持的二级索引数据类型集合

  private long seed; // 随机数种子,用于重现测试场景

  @BeforeAll // 在所有测试方法执行前运行,用于初始化测试环境
  public void beforeAll() throws Exception { // 测试前置方法,初始化存储连接和测试表结构
    initialize(TEST_NAME); // 调用子类实现的初始化方法
    StorageFactory factory = StorageFactory.create(getProperties(TEST_NAME)); // 根据配置属性创建存储工厂
    admin = factory.getStorageAdmin(); // 从工厂获取存储管理接口
    namespace = getNamespace(); // 获取测试命名空间
    secondaryIndexTypes = getSecondaryIndexTypes(); // 获取支持的二级索引类型集合
    createTables(); // 创建测试所需的表结构
    storage = factory.getStorage(); // 从工厂获取存储接口
    seed = System.currentTimeMillis(); // 使用当前时间戳作为随机种子
    System.out.println("The seed used in the secondary index integration test is " + seed); // 输出随机种子以便重现测试
  }

  protected void initialize(String testName) throws Exception { // 初始化方法,供子类重写以执行特定的初始化逻辑
  } // 空实现,子类可根据需要重写

  protected abstract Properties getProperties(String testName); // 抽象方法,子类必须实现以返回存储配置属性

  protected String getNamespace() { // 获取测试命名空间的方法
    return NAMESPACE; // 返回默认的命名空间名称
  }

  protected Set<DataType> getSecondaryIndexTypes() { // 获取支持的二级索引类型集合的方法
    return Sets.newHashSet(DataType.values()); // 返回所有数据类型的集合,默认支持所有类型
  }

  private void createTables() throws ExecutionException { // 创建测试表结构的私有方法
    Map<String, String> options = getCreationOptions(); // 获取表创建选项
    admin.createNamespace(namespace, true, options); // 创建命名空间,如果已存在则忽略
    for (DataType secondaryIndexType : secondaryIndexTypes) { // 遍历每种支持的二级索引类型
      createTable(secondaryIndexType, options); // 为每种类型创建对应的测试表
    }
  }

  protected Map<String, String> getCreationOptions() { // 获取表创建选项的方法,供子类重写
    return Collections.emptyMap(); // 返回空的选项映射,子类可重写以提供特定选项
  }

  private void createTable(DataType secondaryIndexType, Map<String, String> options) // 创建单个测试表的私有方法,根据指定的索引类型和选项
      throws ExecutionException { // 可能抛出存储执行异常
    admin.createTable( // 调用管理接口创建表
        namespace, // 指定命名空间
        getTableName(secondaryIndexType), // 根据索引类型生成表名
        TableMetadata.newBuilder() // 开始构建表元数据
            .addColumn(PARTITION_KEY, DataType.INT) // 添加分区键列,类型为整数
            .addColumn(INDEX_COL_NAME, secondaryIndexType) // 添加索引列,类型为指定的二级索引类型
            .addColumn(COL_NAME, DataType.INT) // 添加普通列,类型为整数
            .addPartitionKey(PARTITION_KEY) // 设置分区键
            .addSecondaryIndex(INDEX_COL_NAME) // 添加二级索引
            .build(), // 完成表元数据构建
        true, // 如果表已存在则忽略
        options); // 应用创建选项
  }

  @AfterAll // 在所有测试方法执行后运行,用于清理测试环境
  public void afterAll() throws Exception { // 测试后置方法,关闭连接并清理测试数据
    try { // 尝试执行清理操作
      dropTables(); // 删除所有测试表
    } catch (Exception e) { // 捕获清理过程中的异常
      logger.warn("Failed to drop tables", e); // 记录删除表失败的警告日志
    }

    try { // 尝试关闭管理接口
      if (admin != null) { // 检查管理接口是否已初始化
        admin.close(); // 关闭管理接口连接
      }
    } catch (Exception e) { // 捕获关闭过程中的异常
      logger.warn("Failed to close admin", e); // 记录关闭管理接口失败的警告日志
    }

    try { // 尝试关闭存储接口
      if (storage != null) { // 检查存储接口是否已初始化
        storage.close(); // 关闭存储接口连接
      }
    } catch (Exception e) { // 捕获关闭过程中的异常
      logger.warn("Failed to close storage", e); // 记录关闭存储接口失败的警告日志
    }
  }

  private void dropTables() throws ExecutionException { // 删除所有测试表的私有方法
    for (DataType secondaryIndexType : secondaryIndexTypes) { // 遍历每种二级索引类型
      admin.dropTable(namespace, getTableName(secondaryIndexType)); // 删除对应的测试表
    }
    admin.dropNamespace(namespace); // 删除测试命名空间
  }

  private void truncateTable(DataType secondaryIndexType) throws ExecutionException { // 清空指定类型测试表的私有方法
    admin.truncateTable(namespace, getTableName(secondaryIndexType)); // 调用管理接口清空表数据
  }

  private String getTableName(DataType secondaryIndexType) { // 根据二级索引类型生成表名的私有方法
    return secondaryIndexType.toString(); // 返回数据类型的字符串表示作为表名
  }

  @Test // 标记为测试方法
  public void scan_WithRandomSecondaryIndexValue_ShouldReturnProperResult() // 测试使用随机二级索引值进行扫描是否能正确返回结果
      throws ExecutionException, IOException { // 可能抛出存储执行异常或IO异常
    for (DataType secondaryIndexType : secondaryIndexTypes) { // 遍历每种支持的二级索引类型
      random.setSeed(seed); // 重置随机数种子以保持测试可重现性

      truncateTable(secondaryIndexType); // 清空当前类型的测试表

      for (int i = 0; i < ATTEMPT_COUNT; i++) { // 执行多次测试以验证稳定性
        // Arrange // 准备测试数据
        Column<?> secondaryIndexValue = // 生成随机值的二级索引列
            getColumnWithRandomValue(random, INDEX_COL_NAME, secondaryIndexType);
        prepareRecords(secondaryIndexType, secondaryIndexValue); // 准备测试记录
        Scan scan = // 构建扫描操作
            Scan.newBuilder() // 开始构建扫描
                .namespace(namespace) // 设置命名空间
                .table(getTableName(secondaryIndexType)) // 设置表名
                .partitionKey(Key.newBuilder().add(secondaryIndexValue).build()) // 使用二级索引值作为分区键
                .build(); // 完成扫描构建

        // Act // 执行扫描操作
        List<Result> results = scanAll(scan); // 执行扫描并获取所有结果

        // Assert // 验证扫描结果
        assertResults(results, secondaryIndexValue); // 断言结果符合预期
      }
    }
  }

  @Test // 标记为测试方法
  public void scan_WithMaxSecondaryIndexValue_ShouldReturnProperResult() // 测试使用最大二级索引值进行扫描是否能正确返回结果
      throws ExecutionException, IOException { // 可能抛出存储执行异常或IO异常

    for (DataType secondaryIndexType : secondaryIndexTypes) { // 遍历每种支持的二级索引类型
      truncateTable(secondaryIndexType); // 清空当前类型的测试表

      // Arrange // 准备测试数据
      Column<?> secondaryIndexValue = getColumnWithMaxValue(INDEX_COL_NAME, secondaryIndexType); // 获取最大值的二级索引列
      prepareRecords(secondaryIndexType, secondaryIndexValue); // 准备测试记录
      Scan scan = // 构建扫描操作
          Scan.newBuilder() // 开始构建扫描
              .namespace(namespace) // 设置命名空间
              .table(getTableName(secondaryIndexType)) // 设置表名
              .partitionKey(Key.newBuilder().add(secondaryIndexValue).build()) // 使用最大索引值作为分区键
              .build(); // 完成扫描构建

      // Act // 执行扫描操作
      List<Result> results = scanAll(scan); // 执行扫描并获取所有结果

      // Assert // 验证扫描结果
      assertResults(results, secondaryIndexValue); // 断言结果符合预期
    }
  }

  @Test // 标记为测试方法
  public void scan_WithMinSecondaryIndexValue_ShouldReturnProperResult() // 测试使用最小二级索引值进行扫描是否能正确返回结果
      throws ExecutionException, IOException { // 可能抛出存储执行异常或IO异常

    for (DataType secondaryIndexType : secondaryIndexTypes) { // 遍历每种支持的二级索引类型
      truncateTable(secondaryIndexType); // 清空当前类型的测试表

      // Arrange // 准备测试数据
      Column<?> secondaryIndexValue = getColumnWithMinValue(INDEX_COL_NAME, secondaryIndexType); // 获取最小值的二级索引列
      prepareRecords(secondaryIndexType, secondaryIndexValue); // 准备测试记录
      Scan scan = // 构建扫描操作
          Scan.newBuilder() // 开始构建扫描
              .namespace(namespace) // 设置命名空间
              .table(getTableName(secondaryIndexType)) // 设置表名
              .partitionKey(Key.newBuilder().add(secondaryIndexValue).build()) // 使用最小索引值作为分区键
              .build(); // 完成扫描构建

      // Act // 执行扫描操作
      List<Result> results = scanAll(scan); // 执行扫描并获取所有结果

      // Assert // 验证扫描结果
      assertResults(results, secondaryIndexValue); // 断言结果符合预期
    }
  }

  @Test // 标记为测试方法
  public void scan_WithSecondaryIndexValueAndConjunctions_ShouldReturnProperResult() // 测试使用二级索引值和条件组合进行扫描是否能正确返回结果
      throws ExecutionException, IOException { // 可能抛出存储执行异常或IO异常
    DataType secondaryIndexType = DataType.INT; // 使用整数类型作为二级索引类型
    truncateTable(secondaryIndexType); // 清空测试表

    // Arrange // 准备测试数据
    Column<?> secondaryIndexValue = // 生成随机值的二级索引列
        getColumnWithRandomValue(random, INDEX_COL_NAME, secondaryIndexType);
    prepareRecords(secondaryIndexType, secondaryIndexValue); // 准备测试记录
    Scan scan = // 构建带条件组合的扫描操作
        Scan.newBuilder() // 开始构建扫描
            .namespace(getNamespace()) // 设置命名空间
            .table(getTableName(secondaryIndexType)) // 设置表名
            .indexKey(Key.ofInt(INDEX_COL_NAME, secondaryIndexValue.getIntValue())) // 使用索引键
            .where(ConditionBuilder.column(PARTITION_KEY).isEqualToInt(1)) // 添加条件:分区键等于1
            .or(ConditionBuilder.column(PARTITION_KEY).isEqualToInt(2)) // 添加OR条件:分区键等于2
            .build(); // 完成扫描构建

    // Act // 执行扫描操作
    List<Result> results = scanAll(scan); // 执行扫描并获取所有结果

    // Assert // 验证扫描结果
    assertThat(results.size()).isEqualTo(2); // 断言结果数量为2
    assertThat(results.get(0).contains(PARTITION_KEY)).isTrue(); // 断言第一条结果包含分区键
    assertThat(results.get(0).getInt(PARTITION_KEY)).isEqualTo(1); // 断言第一条结果的分区键值为1
    assertThat(results.get(0).contains(INDEX_COL_NAME)).isTrue(); // 断言第一条结果包含索引列
    assertThat(results.get(0).getInt(INDEX_COL_NAME)).isEqualTo(secondaryIndexValue.getIntValue()); // 断言第一条结果的索引列值正确
    assertThat(results.get(1).contains(PARTITION_KEY)).isTrue(); // 断言第二条结果包含分区键
    assertThat(results.get(1).getInt(PARTITION_KEY)).isEqualTo(2); // 断言第二条结果的分区键值为2
    assertThat(results.get(1).contains(INDEX_COL_NAME)).isTrue(); // 断言第二条结果包含索引列
    assertThat(results.get(1).getInt(INDEX_COL_NAME)).isEqualTo(secondaryIndexValue.getIntValue()); // 断言第二条结果的索引列值正确
  }

  private void prepareRecords(DataType secondaryIndexType, Column<?> secondaryIndexValue) // 准备测试记录的私有方法,向表中插入指定数量的测试数据
      throws ExecutionException { // 可能抛出存储执行异常
    for (int i = 0; i < DATA_NUM; i++) { // 循环创建指定数量的记录
      Put put = // 构建插入操作
          Put.newBuilder() // 开始构建插入
              .namespace(namespace) // 设置命名空间
              .table(getTableName(secondaryIndexType)) // 设置表名
              .partitionKey(Key.ofInt(PARTITION_KEY, i)) // 设置分区键,使用循环索引
              .value(secondaryIndexValue) // 设置索引列值
              .intValue(COL_NAME, 1) // 设置普通列值为1
              .build(); // 完成插入构建
      storage.put(put); // 执行插入操作
    }
  }

  private void assertResults(List<Result> results, Column<?> secondaryIndexValue) { // 断言扫描结果是否符合预期的私有方法
    assertThat(results.size()).isEqualTo(DATA_NUM); // 断言结果数量等于预期的数据数量

    Set<Integer> partitionKeySet = new HashSet<>(); // 创建用于验证分区键的集合
    for (int i = 0; i < DATA_NUM; i++) { // 循环添加所有预期的分区键值
      partitionKeySet.add(i); // 将索引值添加到集合中
    }

    for (Result result : results) { // 遍历每条结果记录
      assertThat(result.contains(PARTITION_KEY)).isTrue(); // 断言结果包含分区键
      partitionKeySet.remove(result.getInt(PARTITION_KEY)); // 从集合中移除已找到的分区键值
      assertThat(result.contains(INDEX_COL_NAME)).isTrue(); // 断言结果包含索引列
      assertThat(result.getColumns().get(INDEX_COL_NAME)).isEqualTo(secondaryIndexValue); // 断言索引列值等于预期值
      assertThat(result.contains(COL_NAME)).isTrue(); // 断言结果包含普通列
      assertThat(result.getInt(COL_NAME)).isEqualTo(1); // 断言普通列值为1
    }

    assertThat(partitionKeySet).isEmpty(); // 断言所有分区键值都已找到,集合为空
  }

  private List<Result> scanAll(Scan scan) throws ExecutionException, IOException { // 执行完整扫描并返回所有结果的私有方法
    try (Scanner scanner = storage.scan(scan)) { // 创建扫描器并使用try-with-resources确保自动关闭
      return scanner.all(); // 获取并返回所有扫描结果
    }
  }

  protected Column<?> getColumnWithRandomValue( // 获取具有随机值的列的受保护方法,供子类使用
      Random random, String columnName, DataType dataType) { // 参数:随机数生成器、列名、数据类型
    return TestUtils.getColumnWithRandomValue(random, columnName, dataType, true); // 调用测试工具类生成随机值列
  }

  protected Column<?> getColumnWithMinValue(String columnName, DataType dataType) { // 获取具有最小值的列的受保护方法,供子类使用
    return TestUtils.getColumnWithMinValue(columnName, dataType, true); // 调用测试工具类生成最小值列
  }

  protected Column<?> getColumnWithMaxValue(String columnName, DataType dataType) { // 获取具有最大值的列的受保护方法,供子类使用
    return TestUtils.getColumnWithMaxValue(columnName, dataType); // 调用测试工具类生成最大值列
  }

  protected boolean isTimestampTypeSupported() { // 判断是否支持时间戳类型的受保护方法,供子类重写
    return true; // 默认返回true,表示支持时间戳类型
  }
}