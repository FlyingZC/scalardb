package com.scalar.db.api; // 定义包名,该类位于com.scalar.db.api包下,是ScalarDB框架的API层

import com.google.common.collect.ImmutableList;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.exception.storage.NoMutationException;
import com.scalar.db.io.BlobColumn;
import com.scalar.db.io.BooleanColumn;
import com.scalar.db.io.DataType;
import com.scalar.db.io.IntColumn;
import com.scalar.db.io.Key;
import com.scalar.db.io.TextColumn;
import com.scalar.db.service.StorageFactory;
import com.scalar.db.util.TestUtils;
import com.scalar.db.util.TestUtils.ExpectedResult;
import com.scalar.db.util.TestUtils.ExpectedResult.ExpectedResultBuilder;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 设置测试实例生命周期为PER_CLASS,即每个测试类只创建一个实例
public abstract class DistributedStorageIntegrationTestBase { // 定义抽象的分布式存储集成测试基类,为各种存储后端提供通用测试用例
  private static final Logger logger = // 创建SLF4J日志记录器,用于记录测试过程中的日志信息
      LoggerFactory.getLogger(DistributedStorageIntegrationTestBase.class); // 使用当前类作为日志记录器的名称

  private static final String TEST_NAME = "storage"; // 定义测试名称常量,用于标识存储测试
  private static final String NAMESPACE = "int_test_" + TEST_NAME; // 定义命名空间常量,用于隔离测试数据,避免与其他测试冲突
  private static final String TABLE = "test_table"; // 定义表名常量,用于测试的表名称
  private static final String COL_NAME1 = "c1"; // 定义第一列名称常量,作为分区键
  private static final String COL_NAME2 = "c2"; // 定义第二列名称常量,作为TEXT类型列
  private static final String COL_NAME3 = "c3"; // 定义第三列名称常量,作为INT类型列和二级索引
  private static final String COL_NAME4 = "c4"; // 定义第四列名称常量,作为聚类键
  private static final String COL_NAME5 = "c5"; // 定义第五列名称常量,作为BOOLEAN类型列
  private static final String COL_NAME6 = "c6"; // 定义第六列名称常量,作为BLOB类型列

  protected DistributedStorage storage; // 定义受保护的分布式存储实例,用于执行存储操作
  protected DistributedStorageAdmin admin; // 定义受保护的分布式存储管理实例,用于管理命名空间和表
  protected String namespace; // 定义受保护的命名空间变量,存储实际使用的命名空间名称

  @BeforeAll // 标记在所有测试方法之前执行,用于初始化测试环境
  public void beforeAll() throws Exception { // 在所有测试开始前执行的初始化方法,可能会抛出异常
    initialize(getTestName()); // 调用初始化方法,允许子类自定义初始化逻辑
    StorageFactory factory = StorageFactory.create(getProperties(getTestName())); // 创建存储工厂实例,使用测试配置属性
    admin = factory.getStorageAdmin(); // 从工厂获取存储管理实例,用于创建和管理表结构
    namespace = getNamespace(); // 获取命名空间名称
    createTable(); // 创建测试表
    storage = factory.getStorage(); // 从工厂获取存储实例,用于执行数据操作
  }

  protected void initialize(String testName) throws Exception {} // 初始化方法,子类可以重写以实现自定义初始化逻辑

  protected abstract Properties getProperties(String testName); // 抽象方法,子类必须实现,返回测试所需的配置属性

  protected String getTestName() { // 获取测试名称的方法
    return TEST_NAME; // 返回默认测试名称常量
  }

  protected String getNamespace() { // 获取命名空间的方法
    return NAMESPACE; // 返回默认命名空间常量
  }

  protected String getTableName() { // 获取表名的方法
    return TABLE; // 返回默认表名常量
  }

  protected String getColumnName1() { // 获取第一列名称的方法
    return COL_NAME1; // 返回第一列名称常量
  }

  protected String getColumnName2() { // 获取第二列名称的方法
    return COL_NAME2; // 返回第二列名称常量
  }

  protected String getColumnName3() { // 获取第三列名称的方法
    return COL_NAME3; // 返回第三列名称常量
  }

  protected String getColumnName4() { // 获取第四列名称的方法
    return COL_NAME4; // 返回第四列名称常量
  }

  protected String getColumnName5() { // 获取第五列名称的方法
    return COL_NAME5; // 返回第五列名称常量
  }

  protected String getColumnName6() { // 获取第六列名称的方法
    return COL_NAME6; // 返回第六列名称常量
  }

  protected TableMetadata getTableMetadata() { // 获取表元数据的方法,定义表结构
    return TableMetadata.newBuilder() // 创建表元数据构建器
        .addColumn(getColumnName1(), DataType.INT) // 添加第一列,数据类型为INT
        .addColumn(getColumnName2(), DataType.TEXT) // 添加第二列,数据类型为TEXT
        .addColumn(getColumnName3(), DataType.INT) // 添加第三列,数据类型为INT
        .addColumn(getColumnName4(), DataType.INT) // 添加第四列,数据类型为INT
        .addColumn(getColumnName5(), DataType.BOOLEAN) // 添加第五列,数据类型为BOOLEAN
        .addColumn(getColumnName6(), DataType.BLOB) // 添加第六列,数据类型为BLOB
        .addPartitionKey(getColumnName1()) // 设置第一列为分区键
        .addClusteringKey(getColumnName4()) // 设置第四列为聚类键
        .addSecondaryIndex(getColumnName3()) // 在第三列上创建二级索引
        .build(); // 构建表元数据对象
  }

  protected DistributedStorage getStorage() { // 获取存储实例的方法
    return storage; // 返回当前存储实例
  }

  protected DistributedStorageAdmin getAdmin() { // 获取存储管理实例的方法
    return admin; // 返回当前存储管理实例
  }

  private void createTable() throws ExecutionException { // 创建测试表的私有方法
    Map<String, String> options = getCreationOptions(); // 获取创建表的选项配置
    admin.createNamespace(namespace, true, options); // 创建命名空间,true表示如果已存在则忽略
    admin.createTable(namespace, getTableName(), getTableMetadata(), true, options); // 创建表,true表示如果已存在则忽略
  }

  protected int getLargeDataSizeInBytes() { // 获取大数据测试中每条记录的大小
    return 5000; // 返回默认大小为5000字节
  }

  protected Map<String, String> getCreationOptions() { // 获取创建选项的方法,子类可以重写
    return Collections.emptyMap(); // 返回空的选项映射
  }

  @BeforeEach // 标记在每个测试方法之前执行
  public void setUp() throws Exception { // 每个测试前的设置方法
    truncateTable(); // 清空表数据,确保每个测试在干净的环境中运行
  }

  private void truncateTable() throws ExecutionException { // 清空表的私有方法
    admin.truncateTable(namespace, getTableName()); // 调用管理接口清空指定表的所有数据
  }

  @AfterAll // 标记在所有测试方法之后执行
  public void afterAll() throws Exception { // 在所有测试结束后执行的清理方法
    try { // 尝试执行清理操作
      dropTable(); // 删除测试表
    } catch (Exception e) { // 捕获异常
      logger.warn("Failed to drop table", e); // 记录警告日志,表示删除表失败
    }

    try { // 尝试关闭存储管理实例
      if (admin != null) { // 检查管理实例是否为null
        admin.close(); // 关闭存储管理实例,释放资源
      }
    } catch (Exception e) { // 捕获异常
      logger.warn("Failed to close admin", e); // 记录警告日志,表示关闭管理实例失败
    }

    try { // 尝试关闭存储实例
      if (storage != null) { // 检查存储实例是否为null
        storage.close(); // 关闭存储实例,释放资源
      }
    } catch (Exception e) { // 捕获异常
      logger.warn("Failed to close storage", e); // 记录警告日志,表示关闭存储实例失败
    }
  }

  private void dropTable() throws ExecutionException { // 删除表的私有方法
    admin.dropTable(namespace, getTableName()); // 删除测试表
    admin.dropNamespace(namespace); // 删除命名空间
  }

  @Test // 标记为测试方法
  public void operation_NoTargetGiven_ShouldThrowIllegalArgumentException() { // 测试未指定命名空间和表时抛出异常
    // Arrange // 准备测试数据
    Key partitionKey = Key.ofInt(getColumnName1(), 0); // 创建分区键,第一列值为0
    Key clusteringKey = Key.ofInt(getColumnName4(), 0); // 创建聚类键,第四列值为0
    Get get = // 创建Get操作对象
        Get.newBuilder() // 使用构建器创建Get对象
            .table(getTableName()) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build(); // 构建Get对象

    // Act Assert // 执行并断言
    assertThatThrownBy(() -> storage.get(get)).isInstanceOf(IllegalArgumentException.class); // 验证执行get操作抛出IllegalArgumentException异常
  }

  @Test // 标记为测试方法
  public void operation_WrongNamespaceGiven_ShouldThrowIllegalArgumentException() { // 测试指定错误的命名空间时抛出异常
    // Arrange // 准备测试数据
    Key partitionKey = Key.ofInt(getColumnName1(), 0); // 创建分区键
    Key clusteringKey = Key.ofInt(getColumnName4(), 0); // 创建聚类键
    Get get = // 创建Get操作对象
        Get.newBuilder() // 使用构建器
            .namespace("wrong_" + namespace) // 设置错误的命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build(); // 构建Get对象
    // Act Assert // 执行并断言
    assertThatThrownBy(() -> storage.get(get)).isInstanceOf(IllegalArgumentException.class); // 验证抛出IllegalArgumentException异常
  }

  @Test // 标记为测试方法
  public void operation_WrongTableGiven_ShouldThrowIllegalArgumentException() { // 测试指定错误的表名时抛出异常
    // Arrange // 准备测试数据
    Key partitionKey = Key.ofInt(getColumnName1(), 0); // 创建分区键
    Key clusteringKey = Key.ofInt(getColumnName4(), 0); // 创建聚类键
    Get get = // 创建Get操作对象
        Get.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table("wrong_" + getTableName()) // 设置错误的表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build(); // 构建Get对象

    // Act Assert // 执行并断言
    assertThatThrownBy(() -> storage.get(get)).isInstanceOf(IllegalArgumentException.class); // 验证抛出IllegalArgumentException异常
  }

  @Test // 标记为测试方法
  public void operation_DefaultNamespaceGiven_ShouldWorkProperly() { // 测试使用默认命名空间时正常工作
    Properties properties = getProperties(getTestName()); // 获取测试配置属性
    properties.put(DatabaseConfig.DEFAULT_NAMESPACE_NAME, namespace); // 设置默认命名空间配置
    final DistributedStorage storageWithDefaultNamespace = // 创建带有默认命名空间的存储实例
        StorageFactory.create(properties).getStorage(); // 从工厂获取存储实例
    try { // 尝试执行测试
      // Arrange // 准备测试数据
      populateRecords(); // 填充测试数据
      Get get = // 创建Get操作
          Get.newBuilder() // 使用构建器
              .table(getTableName()) // 设置表名,不指定命名空间
              .partitionKey(Key.ofInt(getColumnName1(), 0)) // 设置分区键
              .clusteringKey(Key.ofInt(getColumnName4(), 0)) // 设置聚类键
              .build(); // 构建Get对象
      Scan scan = // 创建Scan操作
          Scan.newBuilder() // 使用构建器
              .table(getTableName()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), 0)) // 设置分区键
              .build(); // 构建Scan对象
      Put put = // 创建Put操作
          Put.newBuilder() // 使用构建器
              .table(getTableName()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), 1)) // 设置分区键
              .clusteringKey(Key.ofInt(getColumnName4(), 0)) // 设置聚类键
              .textValue(getColumnName2(), "foo") // 设置文本值
              .build(); // 构建Put对象
      Delete delete = // 创建Delete操作
          Delete.newBuilder() // 使用构建器
              .table(getTableName()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), 2)) // 设置分区键
              .clusteringKey(Key.ofInt(getColumnName4(), 0)) // 设置聚类键
              .build(); // 构建Delete对象
      Mutation putAsMutation1 = // 创建Put变异操作
          Put.newBuilder() // 使用构建器
              .table(getTableName()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), 3)) // 设置分区键
              .clusteringKey(Key.ofInt(getColumnName4(), 0)) // 设置聚类键
              .textValue(getColumnName2(), "foo") // 设置文本值
              .build(); // 构建Put对象
      Mutation deleteAsMutation2 = // 创建Delete变异操作
          Delete.newBuilder() // 使用构建器
              .table(getTableName()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), 3)) // 设置分区键
              .clusteringKey(Key.ofInt(getColumnName4(), 1)) // 设置聚类键
              .build(); // 构建Delete对象

      // Act Assert // 执行并断言
      Assertions.assertThatCode( // 验证代码执行不抛出异常
              () -> { // 执行lambda表达式
                storageWithDefaultNamespace.get(get); // 执行get操作
                storageWithDefaultNamespace.scan(scan).close(); // 执行scan操作并关闭scanner
                storageWithDefaultNamespace.put(put); // 执行put操作
                storageWithDefaultNamespace.delete(delete); // 执行delete操作
                storageWithDefaultNamespace.mutate( // 执行批量变异操作
                    ImmutableList.of(putAsMutation1, deleteAsMutation2)); // 传入变异操作列表
              })
          .doesNotThrowAnyException(); // 断言不抛出任何异常
    } finally { // 无论是否抛出异常都执行
      if (storageWithDefaultNamespace != null) { // 检查存储实例是否为null
        storageWithDefaultNamespace.close(); // 关闭存储实例
      }
    }
  }

  @Test // 标记为测试方法
  public void get_GetWithPartitionKeyAndClusteringKeyGiven_ShouldRetrieveSingleResult() // 测试使用分区键和聚类键获取单个结果
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    populateRecords(); // 填充测试数据
    int pKey = 0; // 设置分区键值为0

    // Act // 执行操作
    Get get = prepareGet(pKey, 0); // 准备Get操作,分区键为0,聚类键为0
    Optional<Result> actual = storage.get(get); // 执行get操作,获取可选结果

    // Assert // 断言结果
    assertThat(actual.isPresent()).isTrue(); // 验证结果存在
    assertThat(actual.get().contains(getColumnName1())).isTrue(); // 验证结果包含第一列
    assertThat(actual.get().getInt(getColumnName1())).isEqualTo(pKey); // 验证第一列值为0
    assertThat(actual.get().contains(getColumnName4())).isTrue(); // 验证结果包含第四列
    assertThat(actual.get().getInt(getColumnName4())).isEqualTo(0); // 验证第四列值为0
  }

  @Test // 标记为测试方法
  public void get_GetWithoutPartitionKeyGiven_ShouldThrowInvalidUsageException() { // 测试未提供聚类键时抛出异常
    // Arrange // 准备测试数据
    populateRecords(); // 填充测试数据
    int pKey = 0; // 设置分区键值为0

    // Act Assert // 执行并断言
    Key partitionKey = Key.ofInt(getColumnName1(), pKey); // 创建分区键
    Get get = // 创建Get操作
        Get.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .build(); // 构建Get对象,不设置聚类键
    assertThatThrownBy(() -> storage.get(get)).isInstanceOf(IllegalArgumentException.class); // 验证抛出IllegalArgumentException异常
  }

  @Test // 标记为测试方法
  public void get_GetWithProjectionsGiven_ShouldRetrieveSpecifiedValues() // 测试使用投影获取指定列的值
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    populateRecords(); // 填充测试数据
    int pKey = 0; // 设置分区键值为0
    int cKey = 0; // 设置聚类键值为0

    // Act // 执行操作
    Get get = // 创建Get操作
        Get.newBuilder(prepareGet(pKey, cKey)) // 基于基础Get对象构建
            .projections(getColumnName1(), getColumnName2(), getColumnName3(), getColumnName6()) // 设置投影列,只获取这四列
            .build(); // 构建Get对象
    Optional<Result> actual = storage.get(get); // 执行get操作

    // Assert // 断言结果
    assertThat(actual).isNotEmpty(); // 验证结果不为空
    assertThat(actual.get().getContainedColumnNames()) // 验证结果包含的列名
        .containsOnly(getColumnName1(), getColumnName2(), getColumnName3(), getColumnName6()); // 只包含指定的四列
    assertThat(actual.get().getInt(getColumnName1())).isEqualTo(0); // 验证第一列值为0
    assertThat(actual.get().getText(getColumnName2())).isEqualTo("0"); // 验证第二列值为"0"
    assertThat(actual.get().getInt(getColumnName3())).isEqualTo(0); // 验证第三列值为0
    assertThat(actual.get().isNull(getColumnName6())).isTrue(); // 验证第六列为null
  }

  @Test // 标记为测试方法
  public void get_GetWithMatchedConjunctionsGiven_ShouldRetrieveSingleResult() // 测试使用匹配的联合条件获取单个结果
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    populateRecords(); // 填充测试数据
    int pKey = 1; // 设置分区键值为1
    int cKey = 2; // 设置聚类键值为2

    // Act // 执行操作
    Get get = // 创建Get操作
        Get.newBuilder(prepareGet(pKey, cKey)) // 基于基础Get对象构建
            .where(ConditionBuilder.column(getColumnName2()).isEqualToText("3")) // 添加条件:第二列等于"3"
            .and(ConditionBuilder.column(getColumnName3()).isEqualToInt(3)) // 添加AND条件:第三列等于3
            .build(); // 构建Get对象
    Optional<Result> actual = storage.get(get); // 执行get操作

    // Assert // 断言结果
    assertThat(actual.isPresent()).isTrue(); // 验证结果存在
    assertThat(actual.get().getInt(getColumnName1())).isEqualTo(pKey); // 验证第一列值为1
    assertThat(actual.get().getInt(getColumnName4())).isEqualTo(cKey); // 验证第四列值为2
    assertThat(actual.get().getText(getColumnName2())).isEqualTo("3"); // 验证第二列值为"3"
    assertThat(actual.get().getInt(getColumnName3())).isEqualTo(3); // 验证第三列值为3
  }

  @Test // 标记为测试方法
  public void get_GetWithUnmatchedConjunctionsGiven_ShouldReturnEmpty() // 测试使用不匹配的联合条件返回空结果
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    populateRecords(); // 填充测试数据
    int pKey = 1; // 设置分区键值为1
    int cKey = 2; // 设置聚类键值为2

    // Act // 执行操作
    Get get = // 创建Get操作
        Get.newBuilder(prepareGet(pKey, cKey)) // 基于基础Get对象构建
            .where(ConditionBuilder.column(getColumnName2()).isEqualToText("a")) // 添加条件:第二列等于"a"(不匹配)
            .and(ConditionBuilder.column(getColumnName3()).isEqualToInt(3)) // 添加AND条件:第三列等于3
            .build(); // 构建Get对象
    Optional<Result> actual = storage.get(get); // 执行get操作

    // Assert // 断言结果
    assertThat(actual.isPresent()).isFalse(); // 验证结果不存在(空结果)
  }

  @Test // 标记为测试方法
  public void scan_ScanWithProjectionsGiven_ShouldRetrieveSpecifiedValues() // 测试使用投影扫描获取指定列的值
      throws IOException, ExecutionException { // 可能抛出IO异常或执行异常
    // Arrange // 准备测试数据
    populateRecords(); // 填充测试数据
    int pKey = 0; // 设置分区键值为0

    // Act // 执行操作
    Scan scan = // 创建Scan操作
        Scan.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键
            .projection(getColumnName1()) // 添加投影列1
            .projection(getColumnName2()) // 添加投影列2
            .projection(getColumnName3()) // 添加投影列3
            .projection(getColumnName6()) // 添加投影列4
            .build(); // 构建Scan对象
    List<Result> actual = scanAll(scan); // 执行扫描并获取所有结果

    // Assert // 断言结果
    actual.forEach( // 遍历每个结果
        a -> { // 对每个结果执行断言
          assertThat(a.getContainedColumnNames()) // 验证结果包含的列名
              .containsOnly(getColumnName1(), getColumnName2(), getColumnName3(), getColumnName6()); // 只包含指定的四列
          assertThat(a.getInt(getColumnName1())).isEqualTo(0); // 验证第一列值为0
          assertThat(a.isNull(getColumnName6())).isTrue(); // 验证第六列为null
        });
    assertThat(actual.size()).isEqualTo(3); // 验证结果数量为3
    assertThat(actual.get(0).getText(getColumnName2())).isEqualTo("0"); // 验证第一条结果的第二列值为"0"
    assertThat(actual.get(1).getText(getColumnName2())).isEqualTo("1"); // 验证第二条结果的第二列值为"1"
    assertThat(actual.get(2).getText(getColumnName2())).isEqualTo("2"); // 验证第三条结果的第二列值为"2"
    assertThat(actual.get(0).getInt(getColumnName3())).isEqualTo(0); // 验证第一条结果的第三列值为0
    assertThat(actual.get(1).getInt(getColumnName3())).isEqualTo(1); // 验证第二条结果的第三列值为1
    assertThat(actual.get(2).getInt(getColumnName3())).isEqualTo(2); // 验证第三条结果的第三列值为2
  }

  @Test // 标记为测试方法
  public void scan_ScanWithPartitionKeyGivenAndResultsIteratedWithOne_ShouldReturnWhatsPut() // 测试使用one()方法逐个迭代扫描结果
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    // Arrange // 准备测试数据
    populateRecords(); // 填充测试数据
    int pKey = 0; // 设置分区键值为0

    // Act // 执行操作
    Scan scan = // 创建Scan操作
        Scan.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键
            .build(); // 构建Scan对象
    Scanner scanner = storage.scan(scan); // 执行扫描,获取Scanner对象

    // Assert // 断言结果
    List<Result> results = new ArrayList<>(); // 创建结果列表

    Optional<Result> result = scanner.one(); // 获取第一条结果
    assertThat(result.isPresent()).isTrue(); // 验证结果存在
    results.add(result.get()); // 将结果添加到列表

    result = scanner.one(); // 获取第二条结果
    assertThat(result.isPresent()).isTrue(); // 验证结果存在
    results.add(result.get()); // 将结果添加到列表

    result = scanner.one(); // 获取第三条结果
    assertThat(result.isPresent()).isTrue(); // 验证结果存在
    results.add(result.get()); // 将结果添加到列表

    result = scanner.one(); // 尝试获取第四条结果
    assertThat(result.isPresent()).isFalse(); // 验证结果不存在(已遍历完)

    assertThat(results.size()).isEqualTo(3); // 验证结果数量为3
    assertThat(results.get(0).contains(getColumnName1())).isTrue(); // 验证第一条结果包含第一列
    assertThat(results.get(0).getInt(getColumnName1())).isEqualTo(0); // 验证第一条结果的第一列值为0
    assertThat(results.get(0).contains(getColumnName4())).isTrue(); // 验证第一条结果包含第四列
    assertThat(results.get(0).getInt(getColumnName4())).isEqualTo(0); // 验证第一条结果的第四列值为0
    assertThat(results.get(1).contains(getColumnName1())).isTrue(); // 验证第二条结果包含第一列
    assertThat(results.get(1).getInt(getColumnName1())).isEqualTo(0); // 验证第二条结果的第一列值为0
    assertThat(results.get(1).contains(getColumnName4())).isTrue(); // 验证第二条结果包含第四列
    assertThat(results.get(1).getInt(getColumnName4())).isEqualTo(1); // 验证第二条结果的第四列值为1
    assertThat(results.get(2).contains(getColumnName1())).isTrue(); // 验证第三条结果包含第一列
    assertThat(results.get(2).getInt(getColumnName1())).isEqualTo(0); // 验证第三条结果的第一列值为0
    assertThat(results.get(2).contains(getColumnName4())).isTrue(); // 验证第三条结果包含第四列
    assertThat(results.get(2).getInt(getColumnName4())).isEqualTo(2); // 验证第三条结果的第四列值为2

    scanner.close(); // 关闭Scanner,释放资源
  }

  @Test // 标记为测试方法
  public void scan_ScanWithPartitionGivenThreeTimes_ShouldRetrieveResultsProperlyEveryTime() // 测试连续三次扫描都能正确获取结果
      throws IOException, ExecutionException { // 可能抛出IO异常或执行异常
    // Arrange // 准备测试数据
    populateRecords(); // 填充测试数据
    int pKey = 0; // 设置分区键值为0

    // Act // 执行操作
    Scan scan = // 创建Scan操作
        Scan.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键
            .build(); // 构建Scan对象
    double t1 = System.currentTimeMillis(); // 记录第一次扫描开始时间
    List<Result> actual = scanAll(scan); // 执行第一次扫描
    double t2 = System.currentTimeMillis(); // 记录第一次扫描结束时间
    Scanner scanner = storage.scan(scan); // 执行第二次扫描
    scanner.close(); // 立即关闭Scanner
    double t3 = System.currentTimeMillis(); // 记录第二次扫描结束时间
    scanner = storage.scan(scan); // 执行第三次扫描
    scanner.close(); // 立即关闭Scanner
    double t4 = System.currentTimeMillis(); // 记录第三次扫描结束时间

    // Assert // 断言结果
    assertThat(actual.get(0).contains(getColumnName1())).isTrue(); // 验证第一条结果包含第一列
    assertThat(actual.get(0).getInt(getColumnName1())).isEqualTo(pKey); // 验证第一条结果的第一列值为0
    assertThat(actual.get(0).contains(getColumnName4())).isTrue(); // 验证第一条结果包含第四列
    assertThat(actual.get(0).getInt(getColumnName4())).isEqualTo(0); // 验证第一条结果的第四列值为0
    System.err.println("first: " + (t2 - t1) + " (ms)"); // 输出第一次扫描耗时
    System.err.println("second: " + (t3 - t2) + " (ms)"); // 输出第二次扫描耗时
    System.err.println("third: " + (t4 - t3) + " (ms)"); // 输出第三次扫描耗时
  }

  @Test // 标记为测试方法
  public void scan_ScanWithStartInclusiveRangeGiven_ShouldRetrieveResultsOfGivenRange() // 测试使用起始包含的范围扫描
      throws IOException, ExecutionException { // 可能抛出IO异常或执行异常
    // Arrange // 准备测试数据
    populateRecords(); // 填充测试数据
    int pKey = 0; // 设置分区键值为0

    // Act // 执行操作
    Scan scan = // 创建Scan操作
        Scan.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键
            .start(Key.ofInt(getColumnName4(), 0)) // 设置起始范围为0(包含)
            .end(Key.ofInt(getColumnName4(), 2), false) // 设置结束范围为2(不包含)
            .build(); // 构建Scan对象
    List<Result> actual = scanAll(scan); // 执行扫描

    // verify // 验证结果
    assertThat(actual.size()).isEqualTo(2); // 验证结果数量为2
    assertThat(actual.get(0).contains(getColumnName1())).isTrue(); // 验证第一条结果包含第一列
    assertThat(actual.get(0).getInt(getColumnName1())).isEqualTo(0); // 验证第一条结果的第一列值为0
    assertThat(actual.get(0).contains(getColumnName4())).isTrue(); // 验证第一条结果包含第四列
    assertThat(actual.get(0).getInt(getColumnName4())).isEqualTo(0); // 验证第一条结果的第四列值为0
    assertThat(actual.get(1).contains(getColumnName1())).isTrue(); // 验证第二条结果包含第一列
    assertThat(actual.get(1).getInt(getColumnName1())).isEqualTo(0); // 验证第二条结果的第一列值为0
    assertThat(actual.get(1).contains(getColumnName4())).isTrue(); // 验证第二条结果包含第四列
    assertThat(actual.get(1).getInt(getColumnName4())).isEqualTo(1); // 验证第二条结果的第四列值为1
  }

  @Test // 标记为测试方法
  public void scan_ScanWithEndInclusiveRangeGiven_ShouldRetrieveResultsOfGivenRange() // 测试使用结束包含的范围扫描
      throws IOException, ExecutionException { // 可能抛出IO异常或执行异常
    // Arrange // 准备测试数据
    populateRecords(); // 填充测试数据
    int pKey = 0; // 设置分区键值为0

    // Act // 执行操作
    Scan scan = // 创建Scan操作
        Scan.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键
            .start(Key.ofInt(getColumnName4(), 0), false) // 设置起始范围为0(不包含)
            .end(Key.ofInt(getColumnName4(), 2)) // 设置结束范围为2(包含)
            .build(); // 构建Scan对象
    List<Result> actual = scanAll(scan); // 执行扫描

    // verify // 验证结果
    assertThat(actual.size()).isEqualTo(2); // 验证结果数量为2
    assertThat(actual.get(0).contains(getColumnName1())).isTrue(); // 验证第一条结果包含第一列
    assertThat(actual.get(0).getInt(getColumnName1())).isEqualTo(0); // 验证第一条结果的第一列值为0
    assertThat(actual.get(0).contains(getColumnName4())).isTrue(); // 验证第一条结果包含第四列
    assertThat(actual.get(0).getInt(getColumnName4())).isEqualTo(1); // 验证第一条结果的第四列值为1
    assertThat(actual.get(1).contains(getColumnName1())).isTrue(); // 验证第二条结果包含第一列
    assertThat(actual.get(1).getInt(getColumnName1())).isEqualTo(0); // 验证第二条结果的第一列值为0
    assertThat(actual.get(1).contains(getColumnName4())).isTrue(); // 验证第二条结果包含第四列
    assertThat(actual.get(1).getInt(getColumnName4())).isEqualTo(2); // 验证第二条结果的第四列值为2
  }

  @Test // 标记为测试方法
  public void scan_ScanWithOrderAscGiven_ShouldReturnAscendingOrderedResults() // 测试使用升序排序扫描
      throws IOException, ExecutionException { // 可能抛出IO异常或执行异常
    // Arrange // 准备测试数据
    List<Put> puts = preparePuts(); // 准备Put操作列表
    storage.mutate(Arrays.asList(puts.get(0), puts.get(1), puts.get(2))); // 批量插入数据
    Scan scan = // 创建Scan操作
        Scan.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(Key.ofInt(getColumnName1(), 0)) // 设置分区键
            .start(Key.ofInt(getColumnName4(), 0)) // 设置起始范围
            .end(Key.ofInt(getColumnName4(), 2)) // 设置结束范围
            .ordering(Scan.Ordering.asc(getColumnName4())) // 设置按第四列升序排序
            .build(); // 构建Scan对象

    // Act // 执行操作
    List<Result> actual = scanAll(scan); // 执行扫描

    // Assert // 断言结果
    assertThat(actual.size()).isEqualTo(3); // 验证结果数量为3
    assertThat(actual.get(0).contains(getColumnName4())).isTrue(); // 验证第一条结果包含第四列
    assertThat(actual.get(0).getInt(getColumnName4())).isEqualTo(0); // 验证第一条结果的第四列值为0(升序第一个)
    assertThat(actual.get(1).contains(getColumnName4())).isTrue(); // 验证第二条结果包含第四列
    assertThat(actual.get(1).getInt(getColumnName4())).isEqualTo(1); // 验证第二条结果的第四列值为1(升序第二个)
    assertThat(actual.get(2).contains(getColumnName4())).isTrue(); // 验证第三条结果包含第四列
    assertThat(actual.get(2).getInt(getColumnName4())).isEqualTo(2); // 验证第三条结果的第四列值为2(升序第三个)
  }

  @Test // 标记为测试方法
  public void scan_ScanWithOrderDescGiven_ShouldReturnDescendingOrderedResults() // 测试使用降序排序扫描
      throws IOException, ExecutionException { // 可能抛出IO异常或执行异常
    // Arrange // 准备测试数据
    List<Put> puts = preparePuts(); // 准备Put操作列表
    storage.mutate(Arrays.asList(puts.get(0), puts.get(1), puts.get(2))); // 批量插入数据
    Scan scan = // 创建Scan操作
        Scan.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(Key.ofInt(getColumnName1(), 0)) // 设置分区键
            .start(Key.ofInt(getColumnName4(), 0)) // 设置起始范围
            .end(Key.ofInt(getColumnName4(), 2)) // 设置结束范围
            .ordering(Scan.Ordering.desc(getColumnName4())) // 设置按第四列降序排序
            .build(); // 构建Scan对象

    // Act // 执行操作
    List<Result> actual = scanAll(scan); // 执行扫描

    // Assert // 断言结果
    assertThat(actual.size()).isEqualTo(3); // 验证结果数量为3
    assertThat(actual.get(0).contains(getColumnName4())).isTrue(); // 验证第一条结果包含第四列
    assertThat(actual.get(0).getInt(getColumnName4())).isEqualTo(2); // 验证第一条结果的第四列值为2(降序第一个)
    assertThat(actual.get(1).contains(getColumnName4())).isTrue(); // 验证第二条结果包含第四列
    assertThat(actual.get(1).getInt(getColumnName4())).isEqualTo(1); // 验证第二条结果的第四列值为1(降序第二个)
    assertThat(actual.get(2).contains(getColumnName4())).isTrue(); // 验证第三条结果包含第四列
    assertThat(actual.get(2).getInt(getColumnName4())).isEqualTo(0); // 验证第三条结果的第四列值为0(降序第三个)
  }

  @Test // 标记为测试方法
  public void scan_ScanWithLimitGiven_ShouldReturnGivenNumberOfResults() // 测试使用limit限制返回结果数量
      throws IOException, ExecutionException { // 可能抛出IO异常或执行异常
    // setup // 准备测试数据
    List<Put> puts = preparePuts(); // 准备Put操作列表
    storage.mutate(Arrays.asList(puts.get(0), puts.get(1), puts.get(2))); // 批量插入数据

    Scan scan = // 创建Scan操作
        Scan.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(Key.ofInt(getColumnName1(), 0)) // 设置分区键
            .ordering(Scan.Ordering.desc(getColumnName4())) // 设置降序排序
            .limit(1) // 设置限制返回1条结果
            .build(); // 构建Scan对象

    // exercise // 执行操作
    List<Result> actual = scanAll(scan); // 执行扫描

    // verify // 验证结果
    assertThat(actual.size()).isEqualTo(1); // 验证结果数量为1
    assertThat(actual.get(0).contains(getColumnName4())).isTrue(); // 验证结果包含第四列
    assertThat(actual.get(0).getInt(getColumnName4())).isEqualTo(2); // 验证第四列值为2(降序第一个)
  }

  @Test // 标记为测试方法
  public void
      scan_ScanWithClusteringKeyRangeAndConjunctionsGiven_ShouldRetrieveResultsOfBothConditions() // 测试使用聚类键范围和联合条件扫描
          throws IOException, ExecutionException { // 可能抛出IO异常或执行异常
    // Arrange // 准备测试数据
    populateRecords(); // 填充测试数据

    // Act // 执行操作
    Scan scan = // 创建Scan操作
        Scan.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(Key.ofInt(getColumnName1(), 0)) // 设置分区键
            .start(Key.ofInt(getColumnName4(), 0)) // 设置起始范围
            .end(Key.ofInt(getColumnName4(), 2)) // 设置结束范围
            .where(ConditionBuilder.column(getColumnName5()).isEqualToBoolean(true)) // 添加条件:第五列等于true
            .build(); // 构建Scan对象
    List<Result> actual = scanAll(scan); // 执行扫描

    // verify // 验证结果
    assertThat(actual.size()).isEqualTo(2); // 验证结果数量为2
    assertThat(actual.get(0).contains(getColumnName1())).isTrue(); // 验证第一条结果包含第一列
    assertThat(actual.get(0).getInt(getColumnName1())).isEqualTo(0); // 验证第一条结果的第一列值为0
    assertThat(actual.get(0).contains(getColumnName4())).isTrue(); // 验证第一条结果包含第四列
    assertThat(actual.get(0).getInt(getColumnName4())).isEqualTo(0); // 验证第一条结果的第四列值为0
    assertThat(actual.get(1).contains(getColumnName1())).isTrue(); // 验证第二条结果包含第一列
    assertThat(actual.get(1).getInt(getColumnName1())).isEqualTo(0); // 验证第二条结果的第一列值为0
    assertThat(actual.get(1).contains(getColumnName4())).isTrue(); // 验证第二条结果包含第四列
    assertThat(actual.get(1).getInt(getColumnName4())).isEqualTo(2); // 验证第二条结果的第四列值为2
  }

  @Test // 标记为测试方法
  public void scannerIterator_ScanWithPartitionKeyGiven_ShouldRetrieveCorrectResults() // 测试使用迭代器扫描获取正确结果
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    // Arrange // 准备测试数据
    populateRecords(); // 填充测试数据
    int pKey = 0; // 设置分区键值为0

    // Act // 执行操作
    Scan scan = // 创建Scan操作
        Scan.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键
            .build(); // 构建Scan对象
    List<Result> actual = new ArrayList<>(); // 创建结果列表
    Scanner scanner = storage.scan(scan); // 执行扫描,获取Scanner对象
    scanner.forEach(actual::add); // 使用forEach方法遍历并添加所有结果
    scanner.close(); // 关闭Scanner

    // Assert // 断言结果
    assertThat(actual.size()).isEqualTo(3); // 验证结果数量为3
    assertThat(actual.get(0).contains(getColumnName1())).isTrue(); // 验证第一条结果包含第一列
    assertThat(actual.get(0).getInt(getColumnName1())).isEqualTo(0); // 验证第一条结果的第一列值为0
    assertThat(actual.get(0).contains(getColumnName4())).isTrue(); // 验证第一条结果包含第四列
    assertThat(actual.get(0).getInt(getColumnName4())).isEqualTo(0); // 验证第一条结果的第四列值为0
    assertThat(actual.get(1).contains(getColumnName1())).isTrue(); // 验证第二条结果包含第一列
    assertThat(actual.get(1).getInt(getColumnName1())).isEqualTo(0); // 验证第二条结果的第一列值为0
    assertThat(actual.get(1).contains(getColumnName4())).isTrue(); // 验证第二条结果包含第四列
    assertThat(actual.get(1).getInt(getColumnName4())).isEqualTo(1); // 验证第二条结果的第四列值为1
    assertThat(actual.get(2).contains(getColumnName1())).isTrue(); // 验证第三条结果包含第一列
    assertThat(actual.get(2).getInt(getColumnName1())).isEqualTo(0); // 验证第三条结果的第一列值为0
    assertThat(actual.get(2).contains(getColumnName4())).isTrue(); // 验证第三条结果包含第四列
    assertThat(actual.get(2).getInt(getColumnName4())).isEqualTo(2); // 验证第三条结果的第四列值为2
  }

  @Test // 标记为测试方法
  public void scannerIterator_OneAndIteratorCalled_ShouldRetrieveCorrectResults() // 测试先调用one()再调用迭代器
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    // Arrange // 准备测试数据
    populateRecords(); // 填充测试数据
    int pKey = 0; // 设置分区键值为0

    // Act // 执行操作
    Scan scan = // 创建Scan操作
        Scan.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键
            .build(); // 构建Scan对象
    List<Result> actual = new ArrayList<>(); // 创建结果列表
    Scanner scanner = storage.scan(scan); // 执行扫描,获取Scanner对象
    Optional<Result> result = scanner.one(); // 调用one()获取第一条结果
    scanner.forEach(actual::add); // 调用forEach获取剩余结果
    scanner.close(); // 关闭Scanner

    // Assert // 断言结果
    assertThat(result.isPresent()).isTrue(); // 验证one()获取的结果存在
    assertThat(result.get().contains(getColumnName1())).isTrue(); // 验证结果包含第一列
    assertThat(result.get().getInt(getColumnName1())).isEqualTo(0); // 验证第一列值为0
    assertThat(result.get().contains(getColumnName4())).isTrue(); // 验证结果包含第四列
    assertThat(result.get().getInt(getColumnName4())).isEqualTo(0); // 验证第四列值为0

    assertThat(actual.size()).isEqualTo(2); // 验证forEach获取的结果数量为2
    assertThat(actual.get(0).contains(getColumnName1())).isTrue(); // 验证第一条结果包含第一列
    assertThat(actual.get(0).getInt(getColumnName1())).isEqualTo(0); // 验证第一条结果的第一列值为0
    assertThat(actual.get(0).contains(getColumnName4())).isTrue(); // 验证第一条结果包含第四列
    assertThat(actual.get(0).getInt(getColumnName4())).isEqualTo(1); // 验证第一条结果的第四列值为1
    assertThat(actual.get(1).contains(getColumnName1())).isTrue(); // 验证第二条结果包含第一列
    assertThat(actual.get(1).getInt(getColumnName1())).isEqualTo(0); // 验证第二条结果的第一列值为0
    assertThat(actual.get(1).contains(getColumnName4())).isTrue(); // 验证第二条结果包含第四列
    assertThat(actual.get(1).getInt(getColumnName4())).isEqualTo(2); // 验证第二条结果的第四列值为2
  }

  @Test // 标记为测试方法
  public void scannerIterator_AllAndIteratorCalled_ShouldRetrieveCorrectResults() // 测试先调用all()再调用迭代器
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    // Arrange // 准备测试数据
    populateRecords(); // 填充测试数据
    int pKey = 0; // 设置分区键值为0

    // Act // 执行操作
    Scan scan = // 创建Scan操作
        Scan.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键
            .build(); // 构建Scan对象
    List<Result> actual = new ArrayList<>(); // 创建结果列表
    Scanner scanner = storage.scan(scan); // 执行扫描,获取Scanner对象
    List<Result> all = scanner.all(); // 调用all()获取所有结果
    scanner.forEach(actual::add); // 调用forEach获取结果
    scanner.close(); // 关闭Scanner

    // Assert // 断言结果
    assertThat(all.size()).isEqualTo(3); // 验证all()获取的结果数量为3
    assertThat(all.get(0).contains(getColumnName1())).isTrue(); // 验证第一条结果包含第一列
    assertThat(all.get(0).getInt(getColumnName1())).isEqualTo(0); // 验证第一条结果的第一列值为0
    assertThat(all.get(0).contains(getColumnName4())).isTrue(); // 验证第一条结果包含第四列
    assertThat(all.get(0).getInt(getColumnName4())).isEqualTo(0); // 验证第一条结果的第四列值为0
    assertThat(all.get(1).contains(getColumnName1())).isTrue(); // 验证第二条结果包含第一列
    assertThat(all.get(1).getInt(getColumnName1())).isEqualTo(0); // 验证第二条结果的第一列值为0
    assertThat(all.get(1).contains(getColumnName4())).isTrue(); // 验证第二条结果包含第四列
    assertThat(all.get(1).getInt(getColumnName4())).isEqualTo(1); // 验证第二条结果的第四列值为1
    assertThat(all.get(2).contains(getColumnName1())).isTrue(); // 验证第三条结果包含第一列
    assertThat(all.get(2).getInt(getColumnName1())).isEqualTo(0); // 验证第三条结果的第一列值为0
    assertThat(all.get(2).contains(getColumnName4())).isTrue(); // 验证第三条结果包含第四列
    assertThat(all.get(2).getInt(getColumnName4())).isEqualTo(2); // 验证第三条结果的第四列值为2

    assertThat(actual).isEmpty(); // 验证forEach获取的结果为空(因为all()已经消耗了所有结果)
  }

  @Test // 标记为测试方法
  public void scannerIterator_IteratorCalledMultipleTimes_ShouldRetrieveCorrectResults() // 测试多次调用迭代器
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    // Arrange // 准备测试数据
    populateRecords(); // 填充测试数据
    int pKey = 0; // 设置分区键值为0

    // Act // 执行操作
    Scan scan = // 创建Scan操作
        Scan.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键
            .build(); // 构建Scan对象
    List<Result> actual = new ArrayList<>(); // 创建结果列表
    Scanner scanner = storage.scan(scan); // 执行扫描,获取Scanner对象
    actual.add(scanner.iterator().next()); // 调用iterator().next()获取第一条结果
    actual.add(scanner.iterator().next()); // 再次调用iterator().next()获取第二条结果
    actual.add(scanner.iterator().next()); // 再次调用iterator().next()获取第三条结果
    scanner.close(); // 关闭Scanner

    // Assert // 断言结果
    assertThat(actual.size()).isEqualTo(3); // 验证结果数量为3
    assertThat(actual.get(0).contains(getColumnName1())).isTrue(); // 验证第一条结果包含第一列
    assertThat(actual.get(0).getInt(getColumnName1())).isEqualTo(0); // 验证第一条结果的第一列值为0
    assertThat(actual.get(0).contains(getColumnName4())).isTrue(); // 验证第一条结果包含第四列
    assertThat(actual.get(0).getInt(getColumnName4())).isEqualTo(0); // 验证第一条结果的第四列值为0
    assertThat(actual.get(1).contains(getColumnName1())).isTrue(); // 验证第二条结果包含第一列
    assertThat(actual.get(1).getInt(getColumnName1())).isEqualTo(0); // 验证第二条结果的第一列值为0
    assertThat(actual.get(1).contains(getColumnName4())).isTrue(); // 验证第二条结果包含第四列
    assertThat(actual.get(1).getInt(getColumnName4())).isEqualTo(1); // 验证第二条结果的第四列值为1
    assertThat(actual.get(2).contains(getColumnName1())).isTrue(); // 验证第三条结果包含第一列
    assertThat(actual.get(2).getInt(getColumnName1())).isEqualTo(0); // 验证第三条结果的第一列值为0
    assertThat(actual.get(2).contains(getColumnName4())).isTrue(); // 验证第三条结果包含第四列
    assertThat(actual.get(2).getInt(getColumnName4())).isEqualTo(2); // 验证第三条结果的第四列值为2
  }

  @Test // 标记为测试方法
  public void put_SinglePutGiven_ShouldStoreProperly() throws ExecutionException { // 测试单个Put操作正确存储
    // Arrange // 准备测试数据
    int pKey = 0; // 设置分区键值为0
    int cKey = 0; // 设置聚类键值为0
    List<Put> puts = preparePuts(); // 准备Put操作列表
    Key partitionKey = Key.ofInt(getColumnName1(), pKey); // 创建分区键
    Key clusteringKey = Key.ofInt(getColumnName4(), cKey); // 创建聚类键
    Get get = // 创建Get操作
        Get.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build(); // 构建Get对象

    // Act // 执行操作
    storage.put(puts.get(pKey * 2 + cKey)); // 执行Put操作

    // Assert // 断言结果
    Optional<Result> actual = storage.get(get); // 执行Get操作获取结果
    assertThat(actual.isPresent()).isTrue(); // 验证结果存在
    assertThat(actual.get().contains(getColumnName1())).isTrue(); // 验证结果包含第一列
    assertThat(actual.get().getInt(getColumnName1())).isEqualTo(pKey); // 验证第一列值为0
    assertThat(actual.get().contains(getColumnName2())).isTrue(); // 验证结果包含第二列
    assertThat(actual.get().getText(getColumnName2())).isEqualTo(Integer.toString(pKey + cKey)); // 验证第二列值为"0"
    assertThat(actual.get().contains(getColumnName3())).isTrue(); // 验证结果包含第三列
    assertThat(actual.get().getInt(getColumnName3())).isEqualTo(pKey + cKey); // 验证第三列值为0
    assertThat(actual.get().contains(getColumnName4())).isTrue(); // 验证结果包含第四列
    assertThat(actual.get().getInt(getColumnName4())).isEqualTo(cKey); // 验证第四列值为0
    assertThat(actual.get().contains(getColumnName5())).isTrue(); // 验证结果包含第五列
    assertThat(actual.get().getBoolean(getColumnName5())).isEqualTo(cKey % 2 == 0); // 验证第五列值为true
  }

  @Test // 标记为测试方法
  public void put_SinglePutWithIfNotExistsGiven_ShouldStoreProperly() throws ExecutionException { // 测试带IfNotExists条件的单个Put操作
    // Arrange // 准备测试数据
    int pKey = 0; // 设置分区键值为0
    int cKey = 0; // 设置聚类键值为0
    List<Put> puts = preparePuts(); // 准备Put操作列表
    puts.set(0, Put.newBuilder(puts.get(0)).condition(ConditionBuilder.putIfNotExists()).build()); // 设置IfNotExists条件
    Key partitionKey = Key.ofInt(getColumnName1(), pKey); // 创建分区键
    Key clusteringKey = Key.ofInt(getColumnName4(), cKey); // 创建聚类键
    Get get = // 创建Get操作
        Get.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build(); // 构建Get对象

    // Act // 执行操作
    storage.put(puts.get(0)); // 第一次Put操作,应该成功
    assertThatThrownBy( // 验证第二次Put操作抛出异常
            () ->
                storage.put( // 尝试第二次Put
                    Put.newBuilder(puts.get(0)) // 基于原Put对象构建
                        .intValue(getColumnName3(), Integer.MAX_VALUE) // 修改第三列值
                        .build())) // 构建Put对象
        .isInstanceOf(NoMutationException.class); // 验证抛出NoMutationException异常

    // Assert // 断言结果
    Optional<Result> actual = storage.get(get); // 执行Get操作获取结果
    assertThat(actual.isPresent()).isTrue(); // 验证结果存在
    assertThat(actual.get().contains(getColumnName1())).isTrue(); // 验证结果包含第一列
    assertThat(actual.get().getInt(getColumnName1())).isEqualTo(pKey); // 验证第一列值为0
    assertThat(actual.get().contains(getColumnName2())).isTrue(); // 验证结果包含第二列
    assertThat(actual.get().getText(getColumnName2())).isEqualTo(Integer.toString(pKey + cKey)); // 验证第二列值为"0"
    assertThat(actual.get().contains(getColumnName3())).isTrue(); // 验证结果包含第三列
    assertThat(actual.get().getInt(getColumnName3())).isEqualTo(pKey + cKey); // 验证第三列值为0(未被修改)
    assertThat(actual.get().contains(getColumnName4())).isTrue(); // 验证结果包含第四列
    assertThat(actual.get().getInt(getColumnName4())).isEqualTo(cKey); // 验证第四列值为0
    assertThat(actual.get().contains(getColumnName5())).isTrue(); // 验证结果包含第五列
    assertThat(actual.get().getBoolean(getColumnName5())).isEqualTo(cKey % 2 == 0); // 验证第五列值为true
  }

  @Test // 标记为测试方法
  public void put_MultiplePutGiven_ShouldStoreProperly() throws IOException, ExecutionException { // 测试批量Put操作正确存储
    // Arrange // 准备测试数据
    int pKey = 0; // 设置分区键值为0
    int cKey = 0; // 设置聚类键值为0
    List<Put> puts = preparePuts(); // 准备Put操作列表
    Scan scan = // 创建Scan操作
        Scan.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键
            .build(); // 构建Scan对象

    // Act // 执行操作
    assertThatCode(() -> storage.put(Arrays.asList(puts.get(0), puts.get(1), puts.get(2)))) // 验证批量Put不抛出异常
        .doesNotThrowAnyException(); // 断言不抛出任何异常

    // Assert // 断言结果
    List<Result> results = scanAll(scan); // 执行扫描获取所有结果
    assertThat(results.size()).isEqualTo(3); // 验证结果数量为3
    assertThat(results.get(0).contains(getColumnName1())).isTrue(); // 验证第一条结果包含第一列
    assertThat(results.get(0).getInt(getColumnName1())).isEqualTo(0); // 验证第一条结果的第一列值为0
    assertThat(results.get(0).contains(getColumnName4())).isTrue(); // 验证第一条结果包含第四列
    assertThat(results.get(0).getInt(getColumnName4())).isEqualTo(pKey + cKey); // 验证第一条结果的第四列值为0
    assertThat(results.get(1).contains(getColumnName1())).isTrue(); // 验证第二条结果包含第一列
    assertThat(results.get(1).getInt(getColumnName1())).isEqualTo(0); // 验证第二条结果的第一列值为0
    assertThat(results.get(1).contains(getColumnName4())).isTrue(); // 验证第二条结果包含第四列
    assertThat(results.get(1).getInt(getColumnName4())).isEqualTo(pKey + cKey + 1); // 验证第二条结果的第四列值为1
    assertThat(results.get(2).contains(getColumnName1())).isTrue(); // 验证第三条结果包含第一列
    assertThat(results.get(2).getInt(getColumnName1())).isEqualTo(0); // 验证第三条结果的第一列值为0
    assertThat(results.get(2).contains(getColumnName4())).isTrue(); // 验证第三条结果包含第四列
    assertThat(results.get(2).getInt(getColumnName4())).isEqualTo(pKey + cKey + 2); // 验证第三条结果的第四列值为2
  }

  @Test // 标记为测试方法
  public void put_MultiplePutWithIfNotExistsGiven_ShouldStoreProperly() // 测试批量带IfNotExists条件的Put操作
      throws IOException, ExecutionException { // 可能抛出IO异常或执行异常
    // Arrange // 准备测试数据
    int pKey = 0; // 设置分区键值为0
    int cKey = 0; // 设置聚类键值为0
    List<Put> puts = preparePuts(); // 准备Put操作列表
    puts.set(0, Put.newBuilder(puts.get(0)).condition(ConditionBuilder.putIfNotExists()).build()); // 设置第一个Put的IfNotExists条件
    puts.set(1, Put.newBuilder(puts.get(1)).condition(ConditionBuilder.putIfNotExists()).build()); // 设置第二个Put的IfNotExists条件
    puts.set(2, Put.newBuilder(puts.get(2)).condition(ConditionBuilder.putIfNotExists()).build()); // 设置第三个Put的IfNotExists条件
    Scan scan = // 创建Scan操作
        Scan.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键
            .build(); // 构建Scan对象

    // Act // 执行操作
    assertThatCode(() -> storage.put(Arrays.asList(puts.get(0), puts.get(1), puts.get(2)))) // 验证批量Put不抛出异常
        .doesNotThrowAnyException(); // 断言不抛出任何异常

    // Assert // 断言结果
    List<Result> results = scanAll(scan); // 执行扫描获取所有结果
    assertThat(results.size()).isEqualTo(3); // 验证结果数量为3
    assertThat(results.get(0).contains(getColumnName1())).isTrue(); // 验证第一条结果包含第一列
    assertThat(results.get(0).getInt(getColumnName1())).isEqualTo(0); // 验证第一条结果的第一列值为0
    assertThat(results.get(0).contains(getColumnName4())).isTrue(); // 验证第一条结果包含第四列
    assertThat(results.get(0).getInt(getColumnName4())).isEqualTo(pKey + cKey); // 验证第一条结果的第四列值为0
    assertThat(results.get(1).contains(getColumnName1())).isTrue(); // 验证第二条结果包含第一列
    assertThat(results.get(1).getInt(getColumnName1())).isEqualTo(0); // 验证第二条结果的第一列值为0
    assertThat(results.get(1).contains(getColumnName4())).isTrue(); // 验证第二条结果包含第四列
    assertThat(results.get(1).getInt(getColumnName4())).isEqualTo(pKey + cKey + 1); // 验证第二条结果的第四列值为1
    assertThat(results.get(2).contains(getColumnName1())).isTrue(); // 验证第三条结果包含第一列
    assertThat(results.get(2).getInt(getColumnName1())).isEqualTo(0); // 验证第三条结果的第一列值为0
    assertThat(results.get(2).contains(getColumnName4())).isTrue(); // 验证第三条结果包含第四列
    assertThat(results.get(2).getInt(getColumnName4())).isEqualTo(pKey + cKey + 2); // 验证第三条结果的第四列值为2
  }

  @Test // 标记为测试方法
  public void put_PutWithoutValuesGiven_ShouldStoreProperly() throws ExecutionException { // 测试不带值的Put操作
    // Arrange // 准备测试数据
    Key partitionKey = Key.ofInt(getColumnName1(), 0); // 创建分区键
    Key clusteringKey = Key.ofInt(getColumnName4(), 0); // 创建聚类键

    // Act // 执行操作
    assertThatCode( // 验证Put操作不抛出异常
            () ->
                storage.put( // 执行Put操作
                    Put.newBuilder() // 使用构建器
                        .namespace(namespace) // 设置命名空间
                        .table(getTableName()) // 设置表名
                        .partitionKey(partitionKey) // 设置分区键
                        .clusteringKey(clusteringKey) // 设置聚类键
                        .build())) // 构建Put对象,不设置任何列值
        .doesNotThrowAnyException(); // 断言不抛出任何异常

    // Assert // 断言结果
    Optional<Result> result = // 执行Get操作获取结果
        storage.get( // 调用存储的get方法
            Get.newBuilder() // 使用构建器
                .namespace(namespace) // 设置命名空间
                .table(getTableName()) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .clusteringKey(clusteringKey) // 设置聚类键
                .build()); // 构建Get对象
    assertThat(result).isPresent(); // 验证结果存在
  }

  @Test // 标记为测试方法
  public void put_PutWithoutValuesGivenTwice_ShouldStoreProperly() throws ExecutionException { // 测试两次不带值的Put操作
    // Arrange // 准备测试数据
    Key partitionKey = Key.ofInt(getColumnName1(), 0); // 创建分区键
    Key clusteringKey = Key.ofInt(getColumnName4(), 0); // 创建聚类键

    // Act // 执行操作
    assertThatCode( // 验证第一次Put操作不抛出异常
            () ->
                storage.put( // 执行Put操作
                    Put.newBuilder() // 使用构建器
                        .namespace(namespace) // 设置命名空间
                        .table(getTableName()) // 设置表名
                        .partitionKey(partitionKey) // 设置分区键
                        .clusteringKey(clusteringKey) // 设置聚类键
                        .build())) // 构建Put对象
        .doesNotThrowAnyException(); // 断言不抛出任何异常
    assertThatCode( // 验证第二次Put操作不抛出异常
            () ->
                storage.put( // 执行Put操作
                    Put.newBuilder() // 使用构建器
                        .namespace(namespace) // 设置命名空间
                        .table(getTableName()) // 设置表名
                        .partitionKey(partitionKey) // 设置分区键
                        .clusteringKey(clusteringKey) // 设置聚类键
                        .build())) // 构建Put对象
        .doesNotThrowAnyException(); // 断言不抛出任何异常

    // Assert // 断言结果
    Optional<Result> result = // 执行Get操作获取结果
        storage.get( // 调用存储的get方法
            Get.newBuilder() // 使用构建器
                .namespace(namespace) // 设置命名空间
                .table(getTableName()) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .clusteringKey(clusteringKey) // 设置聚类键
                .build()); // 构建Get对象
    assertThat(result).isPresent(); // 验证结果存在
  }

  @Test // 标记为测试方法
  public void put_MultiplePutWithIfNotExistsGivenWhenOneExists_ShouldThrowNoMutationException() // 测试批量带IfNotExists条件的Put操作,当记录已存在时抛出异常
      throws IOException, ExecutionException { // 可能抛出IO异常或执行异常
    // Arrange // 准备测试数据
    int pKey = 0; // 设置分区键值为0
    int cKey = 0; // 设置聚类键值为0
    List<Put> puts = preparePuts(); // 准备Put操作列表
    assertThatCode(() -> storage.put(puts.get(0))).doesNotThrowAnyException(); // 先插入第一条记录
    puts.set(0, Put.newBuilder(puts.get(0)).condition(ConditionBuilder.putIfNotExists()).build()); // 设置第一个Put的IfNotExists条件
    puts.set(1, Put.newBuilder(puts.get(1)).condition(ConditionBuilder.putIfNotExists()).build()); // 设置第二个Put的IfNotExists条件
    puts.set(2, Put.newBuilder(puts.get(2)).condition(ConditionBuilder.putIfNotExists()).build()); // 设置第三个Put的IfNotExists条件
    Scan scan = // 创建Scan操作
        Scan.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键
            .build(); // 构建Scan对象

    // Act // 执行操作
    assertThatThrownBy(() -> storage.put(Arrays.asList(puts.get(0), puts.get(1), puts.get(2)))) // 验证批量Put抛出异常
        .isInstanceOf(NoMutationException.class); // 验证抛出NoMutationException异常

    // Assert // 断言结果
    List<Result> results = scanAll(scan); // 执行扫描获取所有结果
    assertThat(results.size()).isEqualTo(1); // 验证结果数量为1(只有之前插入的记录)
    assertThat(results.get(0).contains(getColumnName4())).isTrue(); // 验证结果包含第四列
    assertThat(results.get(0).getInt(getColumnName4())).isEqualTo(pKey + cKey); // 验证第四列值为0
  }

  @Test // 标记为测试方法
  public void put_MultiplePutWithDifferentConditionsGiven_ShouldStoreProperly() // 测试批量带不同条件的Put操作
      throws IOException, ExecutionException { // 可能抛出IO异常或执行异常
    // Arrange // 准备测试数据
    List<Put> puts = preparePuts(); // 准备Put操作列表
    storage.put(puts.get(1)); // 先插入第二条记录
    puts.set(0, Put.newBuilder(puts.get(0)).condition(ConditionBuilder.putIfNotExists()).build()); // 设置第一个Put的IfNotExists条件
    puts.set( // 设置第二个Put的自定义条件
        1, // 索引为1
        Put.newBuilder(puts.get(1)) // 基于原Put对象构建
            .condition( // 设置条件
                ConditionBuilder.putIf(ConditionBuilder.column(getColumnName2()).isEqualToText("1")) // 条件:第二列等于"1"
                    .build()) // 构建条件
            .build()); // 构建Put对象

    // Act // 执行操作
    assertThatCode(() -> storage.put(Arrays.asList(puts.get(0), puts.get(1)))) // 验证批量Put不抛出异常
        .doesNotThrowAnyException(); // 断言不抛出任何异常

    // Assert // 断言结果
    List<Result> results = // 执行扫描获取所有结果
        scanAll( // 调用scanAll方法
            Scan.newBuilder() // 使用构建器
                .namespace(namespace) // 设置命名空间
                .table(getTableName()) // 设置表名
                .partitionKey(Key.ofInt(getColumnName1(), 0)) // 设置分区键
                .build()); // 构建Scan对象
    assertThat(results.size()).isEqualTo(2); // 验证结果数量为2
    assertThat(results.get(0).contains(getColumnName1())).isTrue(); // 验证第一条结果包含第一列
    assertThat(results.get(0).getInt(getColumnName1())).isEqualTo(0); // 验证第一条结果的第一列值为0
    assertThat(results.get(0).contains(getColumnName4())).isTrue(); // 验证第一条结果包含第四列
    assertThat(results.get(0).getInt(getColumnName4())).isEqualTo(0); // 验证第一条结果的第四列值为0
    assertThat(results.get(1).contains(getColumnName1())).isTrue(); // 验证第二条结果包含第一列
    assertThat(results.get(1).getInt(getColumnName1())).isEqualTo(0); // 验证第二条结果的第一列值为0
    assertThat(results.get(1).contains(getColumnName4())).isTrue(); // 验证第二条结果包含第四列
    assertThat(results.get(1).getInt(getColumnName4())).isEqualTo(1); // 验证第二条结果的第四列值为1
  }

  @Test // 标记为测试方法
  public void put_PutWithIfExistsGivenWhenNoSuchRecord_ShouldThrowNoMutationException() // 测试带IfExists条件的Put操作,当记录不存在时抛出异常
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    int pKey = 0; // 设置分区键值为0
    int cKey = 0; // 设置聚类键值为0
    List<Put> puts = preparePuts(); // 准备Put操作列表
    puts.set(0, Put.newBuilder(puts.get(0)).condition(ConditionBuilder.putIfExists()).build()); // 设置IfExists条件
    Get get = prepareGet(pKey, cKey); // 准备Get操作

    // Act Assert // 执行并断言
    assertThatThrownBy(() -> storage.put(puts.get(0))).isInstanceOf(NoMutationException.class); // 验证抛出NoMutationException异常

    // Assert // 断言结果
    Optional<Result> actual = storage.get(get); // 执行Get操作获取结果
    assertThat(actual.isPresent()).isFalse(); // 验证结果不存在
  }

  @Test // 标记为测试方法
  public void put_PutWithIfExistsGivenWhenSuchRecordExists_ShouldUpdateRecord() // 测试带IfExists条件的Put操作,当记录存在时更新记录
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    int pKey = 0; // 设置分区键值为0
    int cKey = 0; // 设置聚类键值为0
    List<Put> puts = preparePuts(); // 准备Put操作列表
    Get get = prepareGet(pKey, cKey); // 准备Get操作

    // Act Assert // 执行并断言
    storage.put(puts.get(0)); // 先插入记录
    assertThatCode( // 验证更新操作不抛出异常
            () ->
                storage.put( // 执行Put操作
                    Put.newBuilder(puts.get(0)) // 基于原Put对象构建
                        .intValue(getColumnName3(), Integer.MAX_VALUE) // 修改第三列值
                        .condition(ConditionBuilder.putIfExists()) // 设置IfExists条件
                        .build())) // 构建Put对象
        .doesNotThrowAnyException(); // 断言不抛出任何异常

    // Assert // 断言结果
    Optional<Result> actual = storage.get(get); // 执行Get操作获取结果
    assertThat(actual.isPresent()).isTrue(); // 验证结果存在
    Result result = actual.get(); // 获取Result对象
    assertThat(result.contains(getColumnName1())).isTrue(); // 验证结果包含第一列
    assertThat(result.getInt(getColumnName1())).isEqualTo(pKey); // 验证第一列值为0
    assertThat(result.contains(getColumnName4())).isTrue(); // 验证结果包含第四列
    assertThat(result.getInt(getColumnName4())).isEqualTo(cKey); // 验证第四列值为0
    assertThat(result.contains(getColumnName3())).isTrue(); // 验证结果包含第三列
    assertThat(result.getInt(getColumnName3())).isEqualTo(Integer.MAX_VALUE); // 验证第三列值已更新为Integer.MAX_VALUE
  }

  @Test // 标记为测试方法
  public void put_PutWithIfGivenWhenSuchRecordExists_ShouldUpdateRecord() // 测试带自定义If条件的Put操作,当记录存在且条件匹配时更新记录
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    int pKey = 0; // 设置分区键值为0
    int cKey = 0; // 设置聚类键值为0
    List<Put> puts = preparePuts(); // 准备Put操作列表
    Get get = prepareGet(pKey, cKey); // 准备Get操作

    // Act Assert // 执行并断言
    storage.put(puts.get(0)); // 先插入记录
    assertThatCode( // 验证更新操作不抛出异常
            () ->
                storage.put( // 执行Put操作
                    Put.newBuilder(puts.get(0)) // 基于原Put对象构建
                        .intValue(getColumnName3(), Integer.MAX_VALUE) // 修改第三列值
                        .condition( // 设置条件
                            ConditionBuilder.putIf( // 使用putIf条件
                                    ConditionBuilder.column(getColumnName3()) // 条件基于第三列
                                        .isEqualToInt(pKey + cKey)) // 条件:第三列等于0
                                .build()) // 构建条件
                        .build())) // 构建Put对象
        .doesNotThrowAnyException(); // 断言不抛出任何异常

    // Assert // 断言结果
    Optional<Result> actual = storage.get(get); // 执行Get操作获取结果
    assertThat(actual.isPresent()).isTrue(); // 验证结果存在
    Result result = actual.get(); // 获取Result对象
    assertThat(result.contains(getColumnName1())).isTrue(); // 验证结果包含第一列
    assertThat(result.getInt(getColumnName1())).isEqualTo(pKey); // 验证第一列值为0
    assertThat(result.contains(getColumnName4())).isTrue(); // 验证结果包含第四列
    assertThat(result.getInt(getColumnName4())).isEqualTo(cKey); // 验证第四列值为0
    assertThat(result.contains(getColumnName3())).isTrue(); // 验证结果包含第三列
    assertThat(result.getInt(getColumnName3())).isEqualTo(Integer.MAX_VALUE); // 验证第三列值已更新为Integer.MAX_VALUE
  }

  @Test // 标记为测试方法
  public void put_PutWithIfGivenWhenNoSuchRecord_ShouldThrowNoMutationException() // 测试带自定义If条件的Put操作,当记录不存在或条件不匹配时抛出异常
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    int pKey = 0; // 设置分区键值为0
    int cKey = 0; // 设置聚类键值为0
    List<Put> puts = preparePuts(); // 准备Put操作列表
    Get get = prepareGet(pKey, cKey); // 准备Get操作

    // Act Assert // 执行并断言
    storage.put(puts.get(0)); // 先插入记录
    assertThatThrownBy( // 验证更新操作抛出异常
            () ->
                storage.put( // 执行Put操作
                    Put.newBuilder(puts.get(0)) // 基于原Put对象构建
                        .intValue(getColumnName3(), Integer.MAX_VALUE) // 修改第三列值
                        .condition( // 设置条件
                            ConditionBuilder.putIf( // 使用putIf条件
                                    ConditionBuilder.column(getColumnName3()) // 条件基于第三列
                                        .isEqualToInt(pKey + cKey + 1)) // 条件:第三列等于1(不匹配)
                                .build()) // 构建条件
                        .build())) // 构建Put对象
        .isInstanceOf(NoMutationException.class); // 验证抛出NoMutationException异常

    // Assert // 断言结果
    Optional<Result> actual = storage.get(get); // 执行Get操作获取结果
    assertThat(actual.isPresent()).isTrue(); // 验证结果存在
    Result result = actual.get(); // 获取Result对象
    assertThat(result.contains(getColumnName1())).isTrue(); // 验证结果包含第一列
    assertThat(result.getInt(getColumnName1())).isEqualTo(pKey); // 验证第一列值为0
    assertThat(result.contains(getColumnName4())).isTrue(); // 验证结果包含第四列
    assertThat(result.getInt(getColumnName4())).isEqualTo(cKey); // 验证第四列值为0
    assertThat(result.contains(getColumnName3())).isTrue(); // 验证结果包含第三列
    assertThat(result.getInt(getColumnName3())).isEqualTo(pKey + cKey); // 验证第三列值未被修改,仍为0
  }

  @Test // 标记为测试方法
  public void put_PutWithNullValue_ShouldPutProperly() throws ExecutionException { // 测试带null值的Put操作
    // Arrange // 准备测试数据
    Put put = preparePuts().get(0); // 准备Put操作
    storage.put(put); // 先插入记录

    put = // 修改Put对象
        Put.newBuilder(put) // 基于原Put对象构建
            .textValue(getColumnName2(), null) // 设置第二列为null
            .booleanValue(getColumnName5(), null) // 设置第五列为null
            .build(); // 构建Put对象

    // Act // 执行操作
    storage.put(put); // 执行Put操作

    // Assert // 断言结果
    Optional<Result> actual = storage.get(prepareGet(0, 0)); // 执行Get操作获取结果
    assertThat(actual.isPresent()).isTrue(); // 验证结果存在
    Result result = actual.get(); // 获取Result对象
    assertThat(result.contains(getColumnName1())).isTrue(); // 验证结果包含第一列
    assertThat(result.getInt(getColumnName1())).isEqualTo(0); // 验证第一列值为0
    assertThat(result.contains(getColumnName4())).isTrue(); // 验证结果包含第四列
    assertThat(result.getInt(getColumnName4())).isEqualTo(0); // 验证第四列值为0
    assertThat(result.contains(getColumnName2())).isTrue(); // 验证结果包含第二列
    assertThat(result.isNull(getColumnName2())).isTrue(); // 验证第二列为null
    assertThat(result.contains(getColumnName3())).isTrue(); // 验证结果包含第三列
    assertThat(result.getInt(getColumnName3())).isEqualTo(0); // 验证第三列值为0
    assertThat(result.contains(getColumnName5())).isTrue(); // 验证结果包含第五列
    assertThat(result.isNull(getColumnName5())).isTrue(); // 验证第五列为null

    assertThat(result.getContainedColumnNames()) // 验证结果包含的列名
        .isEqualTo( // 等于
            new HashSet<>( // 创建新的哈希集合
                Arrays.asList( // 包含以下列
                    getColumnName1(), // 第一列
                    getColumnName2(), // 第二列
                    getColumnName3(), // 第三列
                    getColumnName4(), // 第四列
                    getColumnName5(), // 第五列
                    getColumnName6()))); // 第六列

    assertThat(result.contains(getColumnName1())).isTrue(); // 验证结果包含第一列
    assertThat(result.isNull(getColumnName1())).isFalse(); // 验证第一列不为null
    assertThat(result.getInt(getColumnName1())).isEqualTo(0); // 验证第一列值为0
    assertThat(result.getAsObject(getColumnName1())).isEqualTo(0); // 验证第一列作为对象值为0

    assertThat(result.contains(getColumnName4())).isTrue(); // 验证结果包含第四列
    assertThat(result.isNull(getColumnName4())).isFalse(); // 验证第四列不为null
    assertThat(result.getInt(getColumnName4())).isEqualTo(0); // 验证第四列值为0
    assertThat(result.getAsObject(getColumnName4())).isEqualTo(0); // 验证第四列作为对象值为0

    assertThat(result.contains(getColumnName2())).isTrue(); // 验证结果包含第二列
    assertThat(result.isNull(getColumnName2())).isTrue(); // 验证第二列为null
    assertThat(result.getText(getColumnName2())).isNull(); // 验证第二列的文本值为null
    assertThat(result.getAsObject(getColumnName2())).isNull(); // 验证第二列作为对象值为null

    assertThat(result.contains(getColumnName3())).isTrue(); // 验证结果包含第三列
    assertThat(result.isNull(getColumnName3())).isFalse(); // 验证第三列不为null
    assertThat(result.getInt(getColumnName3())).isEqualTo(0); // 验证第三列值为0
    assertThat(result.getAsObject(getColumnName3())).isEqualTo(0); // 验证第三列作为对象值为0

    assertThat(result.contains(getColumnName5())).isTrue(); // 验证结果包含第五列
    assertThat(result.isNull(getColumnName5())).isTrue(); // 验证第五列为null
    assertThat(result.getBoolean(getColumnName5())).isFalse(); // 验证第五列的布尔值为false
    assertThat(result.getAsObject(getColumnName5())).isNull(); // 验证第五列作为对象值为null

    assertThat(result.contains(getColumnName6())).isTrue(); // 验证结果包含第六列
    assertThat(result.isNull(getColumnName6())).isTrue(); // 验证第六列为null
    assertThat(result.getBlob(getColumnName6())).isNull(); // 验证第六列的二进制值为null
    assertThat(result.getAsObject(getColumnName6())).isNull(); // 验证第六列作为对象值为null
  }

  @Test // 标记为测试方法
  public void put_withPutIfIsNullWhenRecordDoesNotExist_shouldThrowNoMutationException() // 测试带isNull条件的Put操作,当记录不存在时抛出异常
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    Put putIf = // 创建带isNull条件的Put操作
        Put.newBuilder(preparePuts().get(0)) // 基于原Put对象构建
            .intValue(getColumnName3(), 100) // 设置第三列值为100
            .condition( // 设置条件
                ConditionBuilder.putIf(ConditionBuilder.column(getColumnName3()).isNullInt()) // 条件:第三列为null
                    .build()) // 构建条件
            .enableImplicitPreRead() // 启用隐式预读(用于条件判断)
            .build(); // 构建Put对象

    // Act Assert // 执行并断言
    assertThatThrownBy(() -> storage.put(putIf)).isInstanceOf(NoMutationException.class); // 验证抛出NoMutationException异常

    Optional<Result> result = storage.get(prepareGet(0, 0)); // 执行Get操作获取结果
    assertThat(result).isNotPresent(); // 验证结果不存在
  }

  @Test // 标记为测试方法
  public void delete_DeleteWithPartitionKeyAndClusteringKeyGiven_ShouldDeleteSingleRecordProperly() // 测试使用分区键和聚类键删除单个记录
      throws IOException, ExecutionException { // 可能抛出IO异常或执行异常
    // Arrange // 准备测试数据
    populateRecords(); // 填充测试数据
    int pKey = 0; // 设置分区键值为0
    int cKey = 0; // 设置聚类键值为0
    Key partitionKey = Key.ofInt(getColumnName1(), pKey); // 创建分区键

    // Act // 执行操作
    Delete delete = prepareDelete(pKey, cKey); // 准备Delete操作
    assertThatCode(() -> storage.delete(delete)).doesNotThrowAnyException(); // 验证删除操作不抛出异常

    // Assert // 断言结果
    List<Result> results = // 执行扫描获取剩余结果
        scanAll( // 调用scanAll方法
            Scan.newBuilder() // 使用构建器
                .namespace(namespace) // 设置命名空间
                .table(getTableName()) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .build()); // 构建Scan对象
    assertThat(results.size()).isEqualTo(2); // 验证剩余结果数量为2
    assertThat(results.get(0).contains(getColumnName1())).isTrue(); // 验证第一条结果包含第一列
    assertThat(results.get(0).getInt(getColumnName1())).isEqualTo(0); // 验证第一条结果的第一列值为0
    assertThat(results.get(0).contains(getColumnName4())).isTrue(); // 验证第一条结果包含第四列
    assertThat(results.get(0).getInt(getColumnName4())).isEqualTo(cKey + 1); // 验证第一条结果的第四列值为1
    assertThat(results.get(1).contains(getColumnName1())).isTrue(); // 验证第二条结果包含第一列
    assertThat(results.get(1).getInt(getColumnName1())).isEqualTo(0); // 验证第二条结果的第一列值为0
    assertThat(results.get(1).contains(getColumnName4())).isTrue(); // 验证第二条结果包含第四列
    assertThat(results.get(1).getInt(getColumnName4())).isEqualTo(cKey + 2); // 验证第二条结果的第四列值为2
  }

  @Test // 标记为测试方法
  public void delete_DeleteWithIfExistsGivenWhenNoSuchRecord_ShouldThrowNoMutationException() { // 测试带IfExists条件的Delete操作,当记录不存在时抛出异常
    // Arrange // 准备测试数据
    populateRecords(); // 填充测试数据
    int pKey = 0; // 设置分区键值为0

    // Act Assert // 执行并断言
    Delete delete = prepareDelete(pKey, Integer.MAX_VALUE); // 准备Delete操作,使用不存在的聚类键
    Delete deleteWithCondition = // 创建带IfExists条件的Delete操作
        Delete.newBuilder(delete).condition(ConditionBuilder.deleteIfExists()).build(); // 设置IfExists条件
    assertThatThrownBy(() -> storage.delete(deleteWithCondition)) // 验证删除操作抛出异常
        .isInstanceOf(NoMutationException.class); // 验证抛出NoMutationException异常
  }

  @Test // 标记为测试方法
  public void delete_DeleteWithIfExistsGivenWhenSuchRecordExists_ShouldDeleteProperly() // 测试带IfExists条件的Delete操作,当记录存在时正常删除
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    populateRecords(); // 填充测试数据
    int pKey = 0; // 设置分区键值为0
    int cKey = 0; // 设置聚类键值为0
    Key partitionKey = Key.ofInt(getColumnName1(), pKey); // 创建分区键
    Key clusteringKey = Key.ofInt(getColumnName4(), cKey); // 创建聚类键

    // Act // 执行操作
    Delete delete = prepareDelete(pKey, cKey); // 准备Delete操作
    Delete deleteWithCondition = // 创建带IfExists条件的Delete操作
        Delete.newBuilder(delete).condition(ConditionBuilder.deleteIfExists()).build(); // 设置IfExists条件
    assertThatCode(() -> storage.delete(deleteWithCondition)).doesNotThrowAnyException(); // 验证删除操作不抛出异常

    // Assert // 断言结果
    Optional<Result> actual = // 执行Get操作获取结果
        storage.get( // 调用存储的get方法
            Get.newBuilder() // 使用构建器
                .namespace(namespace) // 设置命名空间
                .table(getTableName()) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .clusteringKey(clusteringKey) // 设置聚类键
                .build()); // 构建Get对象
    assertThat(actual.isPresent()).isFalse(); // 验证结果不存在(记录已被删除)
  }

  @Test // 标记为测试方法
  public void delete_DeleteWithIfGivenWhenNoSuchRecord_ShouldThrowNoMutationException() // 测试带自定义If条件的Delete操作,当条件不匹配时抛出异常
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    populateRecords(); // 填充测试数据
    int pKey = 0; // 设置分区键值为0
    int cKey = 0; // 设置聚类键值为0
    Key partitionKey = Key.ofInt(getColumnName1(), pKey); // 创建分区键
    Key clusteringKey = Key.ofInt(getColumnName4(), cKey); // 创建聚类键

    // Act // 执行操作
    Delete delete = prepareDelete(pKey, cKey); // 准备Delete操作
    Delete deleteWithCondition = // 创建带自定义If条件的Delete操作
        Delete.newBuilder(delete) // 基于原Delete对象构建
            .condition( // 设置条件
                ConditionBuilder.deleteIf( // 使用deleteIf条件
                        ConditionBuilder.column(getColumnName2()) // 条件基于第二列
                            .isEqualToText(Integer.toString(Integer.MAX_VALUE))) // 条件:第二列等于Integer.MAX_VALUE的字符串(不匹配)
                    .build()) // 构建条件
            .build(); // 构建Delete对象
    assertThatThrownBy(() -> storage.delete(deleteWithCondition)) // 验证删除操作抛出异常
        .isInstanceOf(NoMutationException.class); // 验证抛出NoMutationException异常

    // Assert // 断言结果
    Optional<Result> actual = // 执行Get操作获取结果
        storage.get( // 调用存储的get方法
            Get.newBuilder() // 使用构建器
                .namespace(namespace) // 设置命名空间
                .table(getTableName()) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .clusteringKey(clusteringKey) // 设置聚类键
                .build()); // 构建Get对象
    assertThat(actual.isPresent()).isTrue(); // 验证结果存在(记录未被删除)
  }

  @Test // 标记为测试方法
  public void delete_DeleteWithIfGivenWhenSuchRecordExists_ShouldDeleteProperly() // 测试带自定义If条件的Delete操作,当条件匹配时正常删除
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    populateRecords(); // 填充测试数据
    int pKey = 0; // 设置分区键值为0
    int cKey = 0; // 设置聚类键值为0
    Key partitionKey = Key.ofInt(getColumnName1(), pKey); // 创建分区键
    Key clusteringKey = Key.ofInt(getColumnName4(), cKey); // 创建聚类键

    // Act // 执行操作
    Delete delete = prepareDelete(pKey, cKey); // 准备Delete操作
    Delete deleteWithCondition = // 创建带自定义If条件的Delete操作
        Delete.newBuilder(delete) // 基于原Delete对象构建
            .condition( // 设置条件
                ConditionBuilder.deleteIf( // 使用deleteIf条件
                        ConditionBuilder.column(getColumnName2()) // 条件基于第二列
                            .isEqualToText(Integer.toString(pKey))) // 条件:第二列等于"0"(匹配)
                    .build()) // 构建条件
            .build(); // 构建Delete对象
    assertThatCode(() -> storage.delete(deleteWithCondition)).doesNotThrowAnyException(); // 验证删除操作不抛出异常

    // Assert // 断言结果
    Optional<Result> actual = // 执行Get操作获取结果
        storage.get( // 调用存储的get方法
            Get.newBuilder() // 使用构建器
                .namespace(namespace) // 设置命名空间
                .table(getTableName()) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .clusteringKey(clusteringKey) // 设置聚类键
                .build()); // 构建Get对象
    assertThat(actual.isPresent()).isFalse(); // 验证结果不存在(记录已被删除)
  }

  @Test // 标记为测试方法
  public void delete_MultipleDeleteWithDifferentConditionsGiven_ShouldDeleteProperly() // 测试批量带不同条件的Delete操作
      throws IOException, ExecutionException { // 可能抛出IO异常或执行异常
    // Arrange // 准备测试数据
    List<Put> puts = preparePuts(); // 准备Put操作列表
    List<Delete> deletes = prepareDeletes(); // 准备Delete操作列表
    storage.mutate(Arrays.asList(puts.get(0), puts.get(1), puts.get(2))); // 批量插入数据
    deletes.set( // 设置第一个Delete的条件
        0, Delete.newBuilder(deletes.get(0)).condition(ConditionBuilder.deleteIfExists()).build()); // 设置IfExists条件
    deletes.set( // 设置第二个Delete的条件
        1, // 索引为1
        Delete.newBuilder(deletes.get(1)) // 基于原Delete对象构建
            .condition( // 设置条件
                ConditionBuilder.deleteIf( // 使用deleteIf条件
                        ConditionBuilder.column(getColumnName2()).isEqualToText("1")) // 条件:第二列等于"1"
                    .build()) // 构建条件
            .build()); // 构建Delete对象

    // Act // 执行操作
    assertThatCode( // 验证批量删除不抛出异常
            () -> storage.delete(Arrays.asList(deletes.get(0), deletes.get(1), deletes.get(2)))) // 执行批量删除
        .doesNotThrowAnyException(); // 断言不抛出任何异常

    // Assert // 断言结果
    List<Result> results = // 执行扫描获取剩余结果
        scanAll( // 调用scanAll方法
            Scan.newBuilder() // 使用构建器
                .namespace(namespace) // 设置命名空间
                .table(getTableName()) // 设置表名
                .partitionKey(Key.ofInt(getColumnName1(), 0)) // 设置分区键
                .build()); // 构建Scan对象
    assertThat(results.size()).isEqualTo(0); // 验证结果数量为0(所有记录已被删除)
  }

  @Test // 标记为测试方法
  public void delete_ForNonExistingRecord_ShouldDoNothing() throws ExecutionException { // 测试删除不存在的记录时不做任何操作
    // Arrange // 准备测试数据(无)

    // Act Assert // 执行并断言
    assertThatCode(() -> storage.delete(prepareDeletes().get(0))).doesNotThrowAnyException(); // 验证删除操作不抛出异常

    Optional<Result> result = storage.get(prepareGet(0, 0)); // 执行Get操作获取结果
    assertThat(result).isNotPresent(); // 验证结果不存在
  }

  @Test // 标记为测试方法
  public void mutate_MultiplePutGiven_ShouldStoreProperly() throws ExecutionException, IOException { // 测试使用mutate批量Put操作
    // Arrange // 准备测试数据
    int pKey = 0; // 设置分区键值为0
    int cKey = 0; // 设置聚类键值为0
    List<Put> puts = preparePuts(); // 准备Put操作列表
    Scan scan = // 创建Scan操作
        Scan.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键
            .build(); // 构建Scan对象

    // Act // 执行操作
    assertThatCode(() -> storage.mutate(Arrays.asList(puts.get(0), puts.get(1), puts.get(2)))) // 验证批量变异不抛出异常
        .doesNotThrowAnyException(); // 断言不抛出任何异常

    // Assert // 断言结果
    List<Result> results = scanAll(scan); // 执行扫描获取所有结果
    assertThat(results.size()).isEqualTo(3); // 验证结果数量为3
    assertThat(results.get(0).contains(getColumnName1())).isTrue(); // 验证第一条结果包含第一列
    assertThat(results.get(0).getInt(getColumnName1())).isEqualTo(0); // 验证第一条结果的第一列值为0
    assertThat(results.get(0).contains(getColumnName4())).isTrue(); // 验证第一条结果包含第四列
    assertThat(results.get(0).getInt(getColumnName4())).isEqualTo(pKey + cKey); // 验证第一条结果的第四列值为0
    assertThat(results.get(1).contains(getColumnName1())).isTrue(); // 验证第二条结果包含第一列
    assertThat(results.get(1).getInt(getColumnName1())).isEqualTo(0); // 验证第二条结果的第一列值为0
    assertThat(results.get(1).contains(getColumnName4())).isTrue(); // 验证第二条结果包含第四列
    assertThat(results.get(1).getInt(getColumnName4())).isEqualTo(pKey + cKey + 1); // 验证第二条结果的第四列值为1
    assertThat(results.get(2).contains(getColumnName1())).isTrue(); // 验证第三条结果包含第一列
    assertThat(results.get(2).getInt(getColumnName1())).isEqualTo(0); // 验证第三条结果的第一列值为0
    assertThat(results.get(2).contains(getColumnName4())).isTrue(); // 验证第三条结果包含第四列
    assertThat(results.get(2).getInt(getColumnName4())).isEqualTo(pKey + cKey + 2); // 验证第三条结果的第四列值为2
  }

  @Test // 标记为测试方法
  public void mutate_PutAndDeleteGiven_ShouldUpdateAndDeleteRecordsProperly() // 测试使用mutate批量执行Put和Delete操作
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    // Arrange // 准备测试数据
    populateRecords(); // 填充测试数据
    List<Put> puts = preparePuts(); // 准备Put操作列表

    int pKey = 0; // 设置分区键值为0
    int cKey = 0; // 设置聚类键值为0
    Delete delete = prepareDelete(pKey, cKey); // 准备Delete操作

    Scan scan = // 创建Scan操作
        Scan.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(Key.ofInt(getColumnName1(), pKey)) // 设置分区键
            .build(); // 构建Scan对象

    // Act // 执行操作
    assertThatCode( // 验证批量变异不抛出异常
            () ->
                storage.mutate( // 执行批量变异
                    Arrays.asList( // 变异操作列表
                        delete, // 删除操作
                        Put.newBuilder(puts.get(1)) // 更新操作1
                            .intValue(getColumnName3(), Integer.MAX_VALUE) // 修改第三列值
                            .build(), // 构建Put对象
                        Put.newBuilder(puts.get(2)) // 更新操作2
                            .intValue(getColumnName3(), Integer.MIN_VALUE) // 修改第三列值
                            .build()))) // 构建Put对象
        .doesNotThrowAnyException(); // 断言不抛出任何异常

    // Assert // 断言结果
    List<Result> results = scanAll(scan); // 执行扫描获取所有结果
    assertThat(results.size()).isEqualTo(2); // 验证结果数量为2(一条被删除,两条被更新)
    assertThat(results.get(0).contains(getColumnName1())).isTrue(); // 验证第一条结果包含第一列
    assertThat(results.get(0).getInt(getColumnName1())).isEqualTo(0); // 验证第一条结果的第一列值为0
    assertThat(results.get(0).contains(getColumnName3())).isTrue(); // 验证第一条结果包含第三列
    assertThat(results.get(0).getInt(getColumnName3())).isEqualTo(Integer.MAX_VALUE); // 验证第一条结果的第三列值为Integer.MAX_VALUE
    assertThat(results.get(1).contains(getColumnName1())).isTrue(); // 验证第二条结果包含第一列
    assertThat(results.get(1).getInt(getColumnName1())).isEqualTo(0); // 验证第二条结果的第一列值为0
    assertThat(results.get(1).contains(getColumnName3())).isTrue(); // 验证第二条结果包含第三列
    assertThat(results.get(1).getInt(getColumnName3())).isEqualTo(Integer.MIN_VALUE); // 验证第二条结果的第三列值为Integer.MIN_VALUE
  }

  @Test // 标记为测试方法
  public void mutate_SinglePutGiven_ShouldStoreProperly() throws ExecutionException { // 测试使用mutate执行单个Put操作
    // Arrange // 准备测试数据
    int pKey = 0; // 设置分区键值为0
    int cKey = 0; // 设置聚类键值为0
    List<Put> puts = preparePuts(); // 准备Put操作列表
    Key partitionKey = Key.ofInt(getColumnName1(), pKey); // 创建分区键
    Key clusteringKey = Key.ofInt(getColumnName4(), cKey); // 创建聚类键
    Get get = // 创建Get操作
        Get.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build(); // 构建Get对象

    // Act // 执行操作
    storage.mutate(Collections.singletonList(puts.get(pKey * 2 + cKey))); // 执行单个变异操作

    // Assert // 断言结果
    Optional<Result> actual = storage.get(get); // 执行Get操作获取结果
    assertThat(actual.isPresent()).isTrue(); // 验证结果存在
    assertThat(actual.get().contains(getColumnName1())).isTrue(); // 验证结果包含第一列
    assertThat(actual.get().getInt(getColumnName1())).isEqualTo(pKey); // 验证第一列值为0
    assertThat(actual.get().contains(getColumnName2())).isTrue(); // 验证结果包含第二列
    assertThat(actual.get().getText(getColumnName2())).isEqualTo(Integer.toString(pKey + cKey)); // 验证第二列值为"0"
    assertThat(actual.get().contains(getColumnName3())).isTrue(); // 验证结果包含第三列
    assertThat(actual.get().getInt(getColumnName3())).isEqualTo(pKey + cKey); // 验证第三列值为0
    assertThat(actual.get().contains(getColumnName4())).isTrue(); // 验证结果包含第四列
    assertThat(actual.get().getInt(getColumnName4())).isEqualTo(cKey); // 验证第四列值为0
    assertThat(actual.get().contains(getColumnName5())).isTrue(); // 验证结果包含第五列
    assertThat(actual.get().getBoolean(getColumnName5())).isEqualTo(cKey % 2 == 0); // 验证第五列值为true
  }

  @Test // 标记为测试方法
  public void
      mutate_SingleDeleteWithPartitionKeyAndClusteringKeyGiven_ShouldDeleteSingleRecordProperly() // 测试使用mutate执行单个Delete操作
          throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    // Arrange // 准备测试数据
    populateRecords(); // 填充测试数据
    int pKey = 0; // 设置分区键值为0
    int cKey = 0; // 设置聚类键值为0

    // Act // 执行操作
    Key partitionKey = Key.ofInt(getColumnName1(), pKey); // 创建分区键
    Key clusteringKey = Key.ofInt(getColumnName4(), cKey); // 创建聚类键
    Delete delete = // 创建Delete操作
        Delete.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build(); // 构建Delete对象
    assertThatCode(() -> storage.mutate(Collections.singletonList(delete))) // 验证变异操作不抛出异常
        .doesNotThrowAnyException(); // 断言不抛出任何异常

    // Assert // 断言结果
    List<Result> actual = // 执行扫描获取剩余结果
        scanAll( // 调用scanAll方法
            Scan.newBuilder() // 使用构建器
                .namespace(namespace) // 设置命名空间
                .table(getTableName()) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .build()); // 构建Scan对象
    assertThat(actual.size()).isEqualTo(2); // 验证剩余结果数量为2
    assertThat(actual.get(0).contains(getColumnName1())).isTrue(); // 验证第一条结果包含第一列
    assertThat(actual.get(0).getInt(getColumnName1())).isEqualTo(0); // 验证第一条结果的第一列值为0
    assertThat(actual.get(0).contains(getColumnName4())).isTrue(); // 验证第一条结果包含第四列
    assertThat(actual.get(0).getInt(getColumnName4())).isEqualTo(cKey + 1); // 验证第一条结果的第四列值为1
    assertThat(actual.get(1).contains(getColumnName1())).isTrue(); // 验证第二条结果包含第一列
    assertThat(actual.get(1).getInt(getColumnName1())).isEqualTo(0); // 验证第二条结果的第一列值为0
    assertThat(actual.get(1).contains(getColumnName4())).isTrue(); // 验证第二条结果包含第四列
    assertThat(actual.get(1).getInt(getColumnName4())).isEqualTo(cKey + 2); // 验证第二条结果的第四列值为2
  }

  @Test // 标记为测试方法
  public void mutate_EmptyListGiven_ShouldThrowIllegalArgumentException() { // 测试使用mutate传入空列表时抛出异常
    // Act // 执行操作
    assertThatCode(() -> storage.mutate(new ArrayList<>())) // 验证变异操作抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出IllegalArgumentException异常
  }

  @Test // 标记为测试方法
  public void put_PutWithoutClusteringKeyGiven_ShouldThrowIllegalArgumentException() { // 测试Put操作未提供聚类键时抛出异常
    // Arrange // 准备测试数据
    int pKey = 0; // 设置分区键值为0
    Key partitionKey = Key.ofInt(getColumnName1(), pKey); // 创建分区键
    Put put = // 创建Put操作
        Put.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .build(); // 构建Put对象,不设置聚类键

    // Act Assert // 执行并断言
    assertThatCode(() -> storage.put(put)).isInstanceOf(IllegalArgumentException.class); // 验证抛出IllegalArgumentException异常
  }

  @Test // 标记为测试方法
  public void put_IncorrectPutGiven_ShouldThrowIllegalArgumentException() { // 测试Put操作错误使用聚类键时抛出异常
    // Arrange // 准备测试数据
    int pKey = 0; // 设置分区键值为0
    int cKey = 0; // 设置聚类键值为0
    Key partitionKey = Key.ofInt(getColumnName1(), pKey); // 创建分区键
    Put put = // 创建Put操作
        Put.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .intValue(getColumnName4(), cKey) // 错误地将聚类键作为普通列值设置
            .build(); // 构建Put对象

    // Act Assert // 执行并断言
    assertThatCode(() -> storage.put(put)).isInstanceOf(IllegalArgumentException.class); // 验证抛出IllegalArgumentException异常
  }

  @Test // 标记为测试方法
  public void put_PutGivenForIndexedColumnWithNullValue_ShouldPut() throws ExecutionException { // 测试对索引列插入null值
    // Arrange // 准备测试数据
    storage.put( // 先插入一条记录
        Put.newBuilder(preparePuts().get(0)) // 基于Put对象构建
            .value(IntColumn.ofNull(getColumnName3())) // 设置第三列(索引列)为null
            .build()); // 构建Put对象
    Get get = prepareGet(0, 0); // 准备Get操作

    // Act // 执行操作
    Optional<Result> actual = storage.get(get); // 执行Get操作获取结果

    // Assert // 断言结果
    assertThat(actual.isPresent()).isTrue(); // 验证结果存在
    assertThat(actual.get().getColumns().get(getColumnName1())) // 验证第一列
        .isEqualTo(IntColumn.of(getColumnName1(), 0)); // 等于值为0的IntColumn
    assertThat(actual.get().getColumns().get(getColumnName4())) // 验证第四列
        .isEqualTo(IntColumn.of(getColumnName4(), 0)); // 等于值为0的IntColumn
    assertThat(actual.get().getColumns().get(getColumnName3())) // 验证第三列(索引列)
        .isEqualTo(IntColumn.ofNull(getColumnName3())); // 等于null的IntColumn
  }

  @Test // 标记为测试方法
  public void get_GetGivenForIndexedColumn_ShouldGet() throws ExecutionException { // 测试使用索引列进行Get操作
    // Arrange // 准备测试数据
    storage.put(preparePuts().get(0)); // 插入一条记录
    int c3 = 0; // 设置索引列值为0
    Get get = // 创建Get操作
        Get.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .indexKey(Key.ofInt(getColumnName3(), c3)) // 使用索引键(第三列)
            .build(); // 构建Get对象

    // Act // 执行操作
    Optional<Result> actual = storage.get(get); // 执行Get操作获取结果

    // Assert // 断言结果
    assertThat(actual.isPresent()).isTrue(); // 验证结果存在
    assertThat(actual.get().contains(getColumnName1())).isTrue(); // 验证结果包含第一列
    assertThat(actual.get().getInt(getColumnName1())).isEqualTo(0); // 验证第一列值为0
    assertThat(actual.get().contains(getColumnName4())).isTrue(); // 验证结果包含第四列
    assertThat(actual.get().getInt(getColumnName4())).isEqualTo(0); // 验证第四列值为0
  }

  @Test // 标记为测试方法
  public void get_GetGivenForIndexedColumnWithMatchedConjunctions_ShouldGet() // 测试使用索引列和匹配的联合条件进行Get操作
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    storage.put(preparePuts().get(0)); // 插入一条记录
    int c3 = 0; // 设置索引列值为0
    Get get = // 创建Get操作
        Get.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .indexKey(Key.ofInt(getColumnName3(), c3)) // 使用索引键(第三列)
            .where(ConditionBuilder.column(getColumnName2()).isEqualToText("0")) // 添加条件:第二列等于"0"
            .and(ConditionBuilder.column(getColumnName5()).isEqualToBoolean(true)) // 添加AND条件:第五列等于true
            .build(); // 构建Get对象

    // Act // 执行操作
    Optional<Result> actual = storage.get(get); // 执行Get操作获取结果

    // Assert // 断言结果
    assertThat(actual.isPresent()).isTrue(); // 验证结果存在
    assertThat(actual.get().getInt(getColumnName1())).isEqualTo(0); // 验证第一列值为0
    assertThat(actual.get().getInt(getColumnName4())).isEqualTo(0); // 验证第四列值为0
    assertThat(actual.get().getText(getColumnName2())).isEqualTo("0"); // 验证第二列值为"0"
    assertThat(actual.get().getBoolean(getColumnName5())).isEqualTo(true); // 验证第五列值为true
  }

  @Test // 标记为测试方法
  public void get_GetGivenForIndexedColumnWithUnmatchedConjunctions_ShouldReturnEmpty() // 测试使用索引列和不匹配的联合条件进行Get操作
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    storage.put(preparePuts().get(0)); // 插入一条记录
    int c3 = 0; // 设置索引列值为0
    Get get = // 创建Get操作
        Get.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .indexKey(Key.ofInt(getColumnName3(), c3)) // 使用索引键(第三列)
            .where(ConditionBuilder.column(getColumnName2()).isEqualToText("a")) // 添加条件:第二列等于"a"(不匹配)
            .and(ConditionBuilder.column(getColumnName5()).isEqualToBoolean(true)) // 添加AND条件:第五列等于true
            .build(); // 构建Get对象

    // Act // 执行操作
    Optional<Result> actual = storage.get(get); // 执行Get操作获取结果

    // Assert // 断言结果
    assertThat(actual.isPresent()).isFalse(); // 验证结果不存在(空结果)
  }

  @Test // 标记为测试方法
  public void
      get_GetGivenForIndexedColumnMatchingMultipleRecords_ShouldThrowIllegalArgumentException() { // 测试使用索引列匹配多条记录时抛出异常
    // Arrange // 准备测试数据
    populateRecords(); // 填充测试数据
    int c3 = 3; // 设置索引列值为3(会匹配多条记录)
    Get get = // 创建Get操作
        Get.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .indexKey(Key.ofInt(getColumnName3(), c3)) // 使用索引键(第三列)
            .build(); // 构建Get对象

    // Act Assert // 执行并断言
    assertThatThrownBy(() -> storage.get(get)).isInstanceOf(IllegalArgumentException.class); // 验证抛出IllegalArgumentException异常
  }

  @Test // 标记为测试方法
  public void scan_ScanGivenForIndexedColumn_ShouldScan() throws ExecutionException, IOException { // 测试使用索引列进行Scan操作
    // Arrange // 准备测试数据
    populateRecords(); // 填充测试数据
    int c3 = 3; // 设置索引列值为3
    Scan scan = // 创建Scan操作
        Scan.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .indexKey(Key.ofInt(getColumnName3(), c3)) // 使用索引键(第三列)
            .build(); // 构建Scan对象

    // Act // 执行操作
    List<Result> actual = scanAll(scan); // 执行扫描获取所有结果

    // Assert // 断言结果
    assertThat(actual.size()).isEqualTo(3); // 验证结果数量为3
    List<List<Integer>> expectedValues = // 创建预期值列表
        new ArrayList<>( // 创建新的ArrayList
            Arrays.asList( // 包含以下列表
                Arrays.asList(1, 2), // 第一组预期值
                Arrays.asList(2, 1), // 第二组预期值
                Arrays.asList(3, 0))); // 第三组预期值
    for (Result result : actual) { // 遍历每个结果
      assertThat(result.contains(getColumnName1())).isTrue(); // 验证结果包含第一列
      assertThat(result.contains(getColumnName4())).isTrue(); // 验证结果包含第四列

      int col1Val = result.getInt(getColumnName1()); // 获取第一列的值
      int col4Val = result.getInt(getColumnName4()); // 获取第四列的值
      List<Integer> col1AndCol4 = Arrays.asList(col1Val, col4Val); // 创建第一列和第四列的值列表
      assertThat(expectedValues).contains(col1AndCol4); // 验证预期值包含当前值组合
      expectedValues.remove(col1AndCol4); // 从预期值中移除已匹配的组合
    }
    assertThat(expectedValues).isEmpty(); // 验证预期值列表为空(所有结果都已匹配)
  }

  @Test // 标记为测试方法
  public void scan_ScanGivenForNonIndexedColumn_ShouldThrowIllegalArgumentException() { // 测试使用非索引列进行Scan操作时抛出异常
    // Arrange // 准备测试数据
    populateRecords(); // 填充测试数据
    String c2 = "test"; // 设置第二列值为"test"(非索引列)
    Scan scan = // 创建Scan操作
        Scan.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .indexKey(Key.ofText(getColumnName2(), c2)) // 使用非索引列(第二列)
            .build(); // 构建Scan对象

    // Act Assert // 执行并断言
    assertThatThrownBy(() -> scanAll(scan)).isInstanceOf(IllegalArgumentException.class); // 验证抛出IllegalArgumentException异常
  }

  @Test // 标记为测试方法
  public void scan_ScanLargeData_ShouldRetrieveExpectedValues() // 测试扫描大数据量
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    int recordCount = 345; // 设置记录数量为345

    // Arrange // 准备测试数据
    Key partitionKey = Key.ofInt(getColumnName1(), 1); // 创建分区键
    for (int i = 0; i < recordCount; i++) { // 循环插入345条记录
      Key clusteringKey = Key.ofInt(getColumnName4(), i); // 创建聚类键,值为i
      storage.put( // 执行Put操作
          Put.newBuilder() // 使用构建器
              .namespace(namespace) // 设置命名空间
              .table(getTableName()) // 设置表名
              .partitionKey(partitionKey) // 设置分区键
              .clusteringKey(clusteringKey) // 设置聚类键
              .blobValue(getColumnName6(), new byte[getLargeDataSizeInBytes()]) // 设置第六列为大对象数据(5000字节)
              .build()); // 构建Put对象
    }

    Scan scan = // 创建Scan操作
        Scan.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .build(); // 构建Scan对象

    // Act // 执行操作
    List<Result> results = scanAll(scan); // 执行扫描获取所有结果

    // Assert // 断言结果
    assertThat(results.size()).isEqualTo(recordCount); // 验证结果数量为345
    for (int i = 0; i < recordCount; i++) { // 遍历每条结果
      assertThat(results.get(i).getInt(getColumnName1())).isEqualTo(1); // 验证第一列值为1
      assertThat(results.get(i).getInt(getColumnName4())).isEqualTo(i); // 验证第四列值为i
    }
  }

  @Test // 标记为测试方法
  public void scan_ScanLargeDataWithOrdering_ShouldRetrieveExpectedValues() // 测试扫描大数据量并排序
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    int recordCount = 345; // 设置记录数量为345
    int fetchCount = 234; // 设置获取数量为234

    // Arrange // 准备测试数据
    Key partitionKey = Key.ofInt(getColumnName1(), 1); // 创建分区键
    for (int i = 0; i < recordCount; i++) { // 循环插入345条记录
      Key clusteringKey = Key.ofInt(getColumnName4(), i); // 创建聚类键,值为i
      storage.put( // 执行Put操作
          Put.newBuilder() // 使用构建器
              .namespace(namespace) // 设置命名空间
              .table(getTableName()) // 设置表名
              .partitionKey(partitionKey) // 设置分区键
              .clusteringKey(clusteringKey) // 设置聚类键
              .blobValue(getColumnName6(), new byte[getLargeDataSizeInBytes()]) // 设置第六列为大对象数据
              .build()); // 构建Put对象
    }

    Scan scanAsc = // 创建升序扫描操作
        Scan.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .ordering(Scan.Ordering.asc(getColumnName4())) // 设置按第四列升序排序
            .build(); // 构建Scan对象
    Scan scanDesc = // 创建降序扫描操作
        Scan.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .ordering(Scan.Ordering.desc(getColumnName4())) // 设置按第四列降序排序
            .build(); // 构建Scan对象

    // Act // 执行操作
    List<Result> resultsAsc = new ArrayList<>(); // 创建升序结果列表
    try (Scanner scanner = storage.scan(scanAsc)) { // 执行升序扫描,使用try-with-resources自动关闭
      Iterator<Result> iterator = scanner.iterator(); // 获取迭代器
      for (int i = 0; i < fetchCount; i++) { // 循环获取234条结果
        resultsAsc.add(iterator.next()); // 添加到结果列表
      }
    }

    List<Result> resultsDesc = new ArrayList<>(); // 创建降序结果列表
    try (Scanner scanner = storage.scan(scanDesc)) { // 执行降序扫描,使用try-with-resources自动关闭
      Iterator<Result> iterator = scanner.iterator(); // 获取迭代器
      for (int i = 0; i < fetchCount; i++) { // 循环获取234条结果
        resultsDesc.add(iterator.next()); // 添加到结果列表
      }
    }

    // Assert // 断言结果
    assertThat(resultsAsc.size()).isEqualTo(fetchCount); // 验证升序结果数量为234
    for (int i = 0; i < fetchCount; i++) { // 遍历每条结果
      assertThat(resultsAsc.get(i).getInt(getColumnName1())).isEqualTo(1); // 验证第一列值为1
      assertThat(resultsAsc.get(i).getInt(getColumnName4())).isEqualTo(i); // 验证第四列值为i(升序)
    }

    assertThat(resultsDesc.size()).isEqualTo(fetchCount); // 验证降序结果数量为234
    for (int i = 0; i < fetchCount; i++) { // 遍历每条结果
      assertThat(resultsDesc.get(i).getInt(getColumnName1())).isEqualTo(1); // 验证第一列值为1
      assertThat(resultsDesc.get(i).getInt(getColumnName4())).isEqualTo(recordCount - i - 1); // 验证第四列值为344-i(降序)
    }
  }

  @Test // 标记为测试方法
  public void scan_ScanLargeDataWithLimit_ShouldRetrieveExpectedValues() // 测试扫描大数据量并限制返回数量
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    // Arrange // 准备测试数据
    int recordCount = 345; // 设置记录数量为345
    int limit = 234; // 设置限制数量为234

    Key partitionKey = Key.ofInt(getColumnName1(), 1); // 创建分区键
    for (int i = 0; i < recordCount; i++) { // 循环插入345条记录
      Key clusteringKey = Key.ofInt(getColumnName4(), i); // 创建聚类键,值为i
      storage.put( // 执行Put操作
          Put.newBuilder() // 使用构建器
              .namespace(namespace) // 设置命名空间
              .table(getTableName()) // 设置表名
              .partitionKey(partitionKey) // 设置分区键
              .clusteringKey(clusteringKey) // 设置聚类键
              .blobValue(getColumnName6(), new byte[getLargeDataSizeInBytes()]) // 设置第六列为大对象数据
              .build()); // 构建Put对象
    }
    Scan scan = // 创建Scan操作
        Scan.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .limit(limit) // 设置限制返回234条结果
            .build(); // 构建Scan对象

    // Act // 执行操作
    List<Result> results = scanAll(scan); // 执行扫描获取所有结果

    // Assert // 断言结果
    assertThat(results.size()).isEqualTo(limit); // 验证结果数量为234
    for (int i = 0; i < limit; i++) { // 遍历每条结果
      assertThat(results.get(i).getInt(getColumnName1())).isEqualTo(1); // 验证第一列值为1
      assertThat(results.get(i).getInt(getColumnName4())).isEqualTo(i); // 验证第四列值为i
    }
  }

  @Test // 标记为测试方法
  public void scan_ScanAllWithNoLimitGiven_ShouldRetrieveAllRecords() // 测试ScanAll操作不设置limit时获取所有记录
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    // Arrange // 准备测试数据
    populateRecords(); // 填充测试数据
    Scan scanAll = Scan.newBuilder().namespace(namespace).table(getTableName()).all().build(); // 创建ScanAll操作

    // Act // 执行操作
    List<Result> results = scanAll(scanAll); // 执行扫描获取所有结果

    // Assert // 断言结果
    List<ExpectedResult> expectedResults = new ArrayList<>(); // 创建预期结果列表
    IntStream.range(0, 5) // 生成0到4的整数流
        .forEach( // 对每个分区键值执行
            i ->
                IntStream.range(0, 3) // 生成0到2的整数流
                    .forEach( // 对每个聚类键值执行
                        j ->
                            expectedResults.add( // 添加预期结果
                                new ExpectedResultBuilder() // 使用预期结果构建器
                                    .column(IntColumn.of(getColumnName1(), i)) // 添加第一列
                                    .column(IntColumn.of(getColumnName4(), j)) // 添加第四列
                                    .column( // 添加第二列
                                        TextColumn.of(getColumnName2(), Integer.toString(i + j))) // 值为i+j的字符串
                                    .column(IntColumn.of(getColumnName3(), i + j)) // 添加第三列,值为i+j
                                    .column(BooleanColumn.of(getColumnName5(), j % 2 == 0)) // 添加第五列,值为j%2==0
                                    .column(BlobColumn.ofNull(getColumnName6())) // 添加第六列为null
                                    .build()))); // 构建预期结果
    TestUtils.assertResultsContainsExactlyInAnyOrder(results, expectedResults); // 验证结果包含所有预期结果(顺序不限)
  }

  @Test // 标记为测试方法
  public void scan_ScanAllWithLimitGiven_ShouldRetrieveExpectedRecords() // 测试ScanAll操作设置limit时获取指定数量的记录
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    // Arrange // 准备测试数据
    Put p1 = // 创建Put操作1
        Put.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(Key.ofInt(getColumnName1(), 1)) // 设置分区键为1
            .clusteringKey(Key.ofInt(getColumnName4(), 1)) // 设置聚类键为1
            .build(); // 构建Put对象
    Put p2 = // 创建Put操作2
        Put.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(Key.ofInt(getColumnName1(), 1)) // 设置分区键为1
            .clusteringKey(Key.ofInt(getColumnName4(), 2)) // 设置聚类键为2
            .build(); // 构建Put对象
    Put p3 = // 创建Put操作3
        Put.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(Key.ofInt(getColumnName1(), 2)) // 设置分区键为2
            .clusteringKey(Key.ofInt(getColumnName4(), 1)) // 设置聚类键为1
            .build(); // 构建Put对象
    Put p4 = // 创建Put操作4
        Put.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(Key.ofInt(getColumnName1(), 3)) // 设置分区键为3
            .clusteringKey(Key.ofInt(getColumnName4(), 0)) // 设置聚类键为0
            .build(); // 构建Put对象
    storage.put(ImmutableList.of(p1, p2)); // 批量插入p1和p2
    storage.put(p3); // 插入p3
    storage.put(p4); // 插入p4
    Scan scanAll = // 创建ScanAll操作,限制返回2条
        Scan.newBuilder().namespace(namespace).table(getTableName()).all().limit(2).build(); // 构建Scan对象

    // Act // 执行操作
    List<Result> results = scanAll(scanAll); // 执行扫描获取结果

    // Assert // 断言结果
    TestUtils.assertResultsAreASubsetOf( // 验证结果是预期结果的子集
        results, // 实际结果
        ImmutableList.of( // 预期结果列表
            new ExpectedResultBuilder() // 预期结果1
                .column(IntColumn.of(getColumnName1(), 1)) // 第一列值为1
                .column(IntColumn.of(getColumnName4(), 1)) // 第四列值为1
                .column(TextColumn.ofNull(getColumnName2())) // 第二列为null
                .column(IntColumn.ofNull(getColumnName3())) // 第三列为null
                .column(BooleanColumn.ofNull(getColumnName5())) // 第五列为null
                .column(BlobColumn.ofNull(getColumnName6())) // 第六列为null
                .build(), // 构建预期结果
            new ExpectedResultBuilder() // 预期结果2
                .column(IntColumn.of(getColumnName1(), 1)) // 第一列值为1
                .column(IntColumn.of(getColumnName4(), 2)) // 第四列值为2
                .column(TextColumn.ofNull(getColumnName2())) // 第二列为null
                .column(IntColumn.ofNull(getColumnName3())) // 第三列为null
                .column(BooleanColumn.ofNull(getColumnName5())) // 第五列为null
                .column(BlobColumn.ofNull(getColumnName6())) // 第六列为null
                .build(), // 构建预期结果
            new ExpectedResultBuilder() // 预期结果3
                .column(IntColumn.of(getColumnName1(), 2)) // 第一列值为2
                .column(IntColumn.of(getColumnName4(), 1)) // 第四列值为1
                .column(TextColumn.ofNull(getColumnName2())) // 第二列为null
                .column(IntColumn.ofNull(getColumnName3())) // 第三列为null
                .column(BooleanColumn.ofNull(getColumnName5())) // 第五列为null
                .column(BlobColumn.ofNull(getColumnName6())) // 第六列为null
                .build(), // 构建预期结果
            new ExpectedResultBuilder() // 预期结果4
                .column(IntColumn.of(getColumnName1(), 3)) // 第一列值为3
                .column(IntColumn.of(getColumnName4(), 0)) // 第四列值为0
                .column(TextColumn.ofNull(getColumnName2())) // 第二列为null
                .column(IntColumn.ofNull(getColumnName3())) // 第三列为null
                .column(BooleanColumn.ofNull(getColumnName5())) // 第五列为null
                .column(BlobColumn.ofNull(getColumnName6())) // 第六列为null
                .build())); // 构建预期结果
    assertThat(results).hasSize(2); // 验证结果数量为2
  }

  @Test // 标记为测试方法
  public void scan_ScanAllWithProjectionsGiven_ShouldRetrieveSpecifiedValues() // 测试ScanAll操作使用投影获取指定列的值
      throws IOException, ExecutionException { // 可能抛出IO异常或执行异常
    // Arrange // 准备测试数据
    populateRecords(); // 填充测试数据

    // Act // 执行操作
    Scan scanAll = // 创建ScanAll操作,设置投影
        Scan.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .all() // 扫描所有记录
            .projections(getColumnName1(), getColumnName2(), getColumnName3(), getColumnName6()) // 设置投影列
            .build(); // 构建Scan对象
    List<Result> actualResults = scanAll(scanAll); // 执行扫描获取所有结果

    // Assert // 断言结果
    List<ExpectedResult> expectedResults = new ArrayList<>(); // 创建预期结果列表
    IntStream.range(0, 5) // 生成0到4的整数流
        .forEach( // 对每个分区键值执行
            i ->
                IntStream.range(0, 3) // 生成0到2的整数流
                    .forEach( // 对每个聚类键值执行
                        j ->
                            expectedResults.add( // 添加预期结果
                                new ExpectedResultBuilder() // 使用预期结果构建器
                                    .column(IntColumn.of(getColumnName1(), i)) // 添加第一列
                                    .column( // 添加第二列
                                        TextColumn.of(getColumnName2(), Integer.toString(i + j))) // 值为i+j的字符串
                                    .column(IntColumn.of(getColumnName3(), i + j)) // 添加第三列,值为i+j
                                    .column(BlobColumn.ofNull(getColumnName6())) // 添加第六列为null
                                    .build()))); // 构建预期结果
    TestUtils.assertResultsContainsExactlyInAnyOrder(actualResults, expectedResults); // 验证结果包含所有预期结果
    actualResults.forEach( // 遍历每个实际结果
        actualResult ->
            assertThat(actualResult.getContainedColumnNames()) // 验证结果包含的列名
                .containsOnly( // 只包含
                    getColumnName1(), getColumnName2(), getColumnName3(), getColumnName6())); // 指定的四列
  }

  @Test // 标记为测试方法
  public void scan_ScanAllWithLargeData_ShouldRetrieveExpectedValues() // 测试ScanAll操作扫描大数据量
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    // Arrange // 准备测试数据
    for (int i = 0; i < 345; i++) { // 循环插入345条记录
      Key partitionKey = Key.ofInt(getColumnName1(), i % 4); // 创建分区键,值为i%4(0-3循环)
      Key clusteringKey = Key.ofInt(getColumnName4(), i); // 创建聚类键,值为i
      storage.put( // 执行Put操作
          Put.newBuilder() // 使用构建器
              .namespace(namespace) // 设置命名空间
              .table(getTableName()) // 设置表名
              .partitionKey(partitionKey) // 设置分区键
              .clusteringKey(clusteringKey) // 设置聚类键
              .blobValue(getColumnName6(), new byte[getLargeDataSizeInBytes()]) // 设置第六列为大对象数据
              .build()); // 构建Put对象
    }
    Scan scan = Scan.newBuilder().namespace(namespace).table(getTableName()).all().build(); // 创建ScanAll操作

    // Act // 执行操作
    List<Result> results = scanAll(scan); // 执行扫描获取所有结果

    // Assert // 断言结果
    List<ExpectedResult> expectedResults = new ArrayList<>(); // 创建预期结果列表
    for (int i = 0; i < 345; i++) { // 循环创建345个预期结果
      expectedResults.add( // 添加预期结果
          new ExpectedResultBuilder() // 使用预期结果构建器
              .column(IntColumn.of(getColumnName1(), i % 4)) // 添加第一列,值为i%4
              .column(IntColumn.of(getColumnName4(), i)) // 添加第四列,值为i
              .column(TextColumn.ofNull(getColumnName2())) // 添加第二列为null
              .column(IntColumn.ofNull(getColumnName3())) // 添加第三列为null
              .column(BooleanColumn.ofNull(getColumnName5())) // 添加第五列为null
              .column( // 添加第六列
                  BlobColumn.of(getColumnName6(), new byte[getLargeDataSizeInBytes()])) // 值为大对象数据
              .build()); // 构建预期结果
    }
    TestUtils.assertResultsContainsExactlyInAnyOrder(results, expectedResults); // 验证结果包含所有预期结果
  }

  @Test // 标记为测试方法
  public void get_GetWithProjectionsGivenOnNonPrimaryKey_ShouldRetrieveOnlyProjectedColumns() // 测试Get操作使用投影获取非主键列
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    Put put = // 创建Put操作
        Put.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(Key.ofInt(getColumnName1(), 0)) // 设置分区键为0
            .clusteringKey(Key.ofInt(getColumnName4(), 0)) // 设置聚类键为0
            .textValue(getColumnName2(), "foo") // 设置第二列值为"foo"
            .intValue(getColumnName3(), 0) // 设置第三列值为0
            .booleanValue(getColumnName5(), true) // 设置第五列值为true
            .build(); // 构建Put对象
    storage.put(put); // 执行Put操作

    // Act // 执行操作
    Get get = // 创建Get操作,设置投影
        Get.newBuilder(prepareGet(0, 0)) // 基于基础Get对象构建
            .projection(getColumnName3()) // 添加投影列3
            .projection(getColumnName5()) // 添加投影列5
            .build(); // 构建Get对象
    Optional<Result> actual = storage.get(get); // 执行Get操作获取结果

    // Assert // 断言结果
    assertThat(actual.isPresent()).isTrue(); // 验证结果存在
    Result result = actual.get(); // 获取Result对象
    assertThat(result.getContainedColumnNames()).containsOnly(getColumnName3(), getColumnName5()); // 验证结果只包含第三列和第五列
    assertThat(result.getInt(getColumnName3())).isEqualTo(0); // 验证第三列值为0
    assertThat(result.getBoolean(getColumnName5())).isTrue(); // 验证第五列值为true
  }

  @Test // 标记为测试方法
  public void scan_ScanWithProjectionsGivenOnNonPrimaryKey_ShouldRetrieveOnlyProjectedColumns() // 测试Scan操作使用投影获取非主键列
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    // Arrange // 准备测试数据
    Put put = // 创建Put操作
        Put.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(Key.ofInt(getColumnName1(), 0)) // 设置分区键为0
            .clusteringKey(Key.ofInt(getColumnName4(), 0)) // 设置聚类键为0
            .textValue(getColumnName2(), "foo") // 设置第二列值为"foo"
            .intValue(getColumnName3(), 0) // 设置第三列值为0
            .booleanValue(getColumnName5(), true) // 设置第五列值为true
            .build(); // 构建Put对象
    storage.put(put); // 执行Put操作

    // Act // 执行操作
    Scan scan = // 创建Scan操作,设置投影
        Scan.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(Key.ofInt(getColumnName1(), 0)) // 设置分区键
            .projection(getColumnName3()) // 添加投影列3
            .projection(getColumnName5()) // 添加投影列5
            .build(); // 构建Scan对象
    List<Result> results = scanAll(scan); // 执行扫描获取所有结果

    // Assert // 断言结果
    assertThat(results.size()).isEqualTo(1); // 验证结果数量为1
    assertThat(results.get(0).getContainedColumnNames()) // 验证结果包含的列名
        .containsOnly(getColumnName3(), getColumnName5()); // 只包含第三列和第五列
    assertThat(results.get(0).getInt(getColumnName3())).isEqualTo(0); // 验证第三列值为0
    assertThat(results.get(0).getBoolean(getColumnName5())).isTrue(); // 验证第五列值为true
  }

  @Test // 标记为测试方法
  public void scan_ScanAllWithProjectionsGivenOnNonPrimaryKey_ShouldRetrieveOnlyProjectedColumns() // 测试ScanAll操作使用投影获取非主键列
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    // Arrange // 准备测试数据
    Put put = // 创建Put操作
        Put.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .partitionKey(Key.ofInt(getColumnName1(), 0)) // 设置分区键为0
            .clusteringKey(Key.ofInt(getColumnName4(), 0)) // 设置聚类键为0
            .textValue(getColumnName2(), "foo") // 设置第二列值为"foo"
            .intValue(getColumnName3(), 0) // 设置第三列值为0
            .booleanValue(getColumnName5(), true) // 设置第五列值为true
            .build(); // 构建Put对象
    storage.put(put); // 执行Put操作

    // Act // 执行操作
    Scan scanAll = // 创建ScanAll操作,设置投影
        Scan.newBuilder() // 使用构建器
            .namespace(namespace) // 设置命名空间
            .table(getTableName()) // 设置表名
            .all() // 扫描所有记录
            .projection(getColumnName3()) // 添加投影列3
            .projection(getColumnName5()) // 添加投影列5
            .build(); // 构建Scan对象
    List<Result> results = scanAll(scanAll); // 执行扫描获取所有结果

    // Assert // 断言结果
    assertThat(results.size()).isEqualTo(1); // 验证结果数量为1
    assertThat(results.get(0).getContainedColumnNames()) // 验证结果包含的列名
        .containsOnly(getColumnName3(), getColumnName5()); // 只包含第三列和第五列
    assertThat(results.get(0).getInt(getColumnName3())).isEqualTo(0); // 验证第三列值为0
    assertThat(results.get(0).getBoolean(getColumnName5())).isTrue(); // 验证第五列值为true
  }

  @Test // 标记为测试方法
  public void scan_ScanAllLargeData_ShouldRetrieveExpectedValues() // 测试ScanAll操作扫描大数据量
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    int recordCount = 345; // 设置记录数量为345

    // Arrange // 准备测试数据
    Key clusteringKey = Key.ofInt(getColumnName4(), 1); // 创建聚类键,值为1(固定)
    for (int i = 0; i < recordCount; i++) { // 循环插入345条记录
      Key partitionKey = Key.ofInt(getColumnName1(), i); // 创建分区键,值为i
      storage.put( // 执行Put操作
          Put.newBuilder() // 使用构建器
              .namespace(namespace) // 设置命名空间
              .table(getTableName()) // 设置表名
              .partitionKey(partitionKey) // 设置分区键
              .clusteringKey(clusteringKey) // 设置聚类键
              .blobValue(getColumnName6(), new byte[getLargeDataSizeInBytes()]) // 设置第六列为大对象数据
              .build()); // 构建Put对象
    }

    Scan scanAll = Scan.newBuilder().namespace(namespace).table(getTableName()).all().build(); // 创建ScanAll操作

    // Act // 执行操作
    List<Result> results = scanAll(scanAll); // 执行扫描获取所有结果

    // Assert // 断言结果
    assertThat(results.size()).isEqualTo(recordCount); // 验证结果数量为345

    Set<Integer> partitionKeys = new HashSet<>(); // 创建分区键集合
    for (int i = 0; i < recordCount; i++) { // 遍历每条结果
      partitionKeys.add(results.get(i).getInt(getColumnName1())); // 添加第一列值到集合
      assertThat(results.get(i).getInt(getColumnName4())).isEqualTo(1); // 验证第四列值为1
    }
    assertThat(partitionKeys.size()).isEqualTo(recordCount); // 验证分区键集合大小为345
    assertThat(partitionKeys).allMatch(i -> i >= 0 && i < recordCount); // 验证所有分区键值都在0-344范围内
  }

  @Test // 标记为测试方法
  public void scan_ScanAllLargeDataWithLimit_ShouldRetrieveExpectedValues() // 测试ScanAll操作扫描大数据量并限制返回数量
      throws ExecutionException, IOException { // 可能抛出执行异常或IO异常
    // Arrange // 准备测试数据
    int recordCount = 345; // 设置记录数量为345
    int limit = 234; // 设置限制数量为234

    Key clusteringKey = Key.ofInt(getColumnName4(), 1); // 创建聚类键,值为1(固定)
    for (int i = 0; i < recordCount; i++) { // 循环插入345条记录
      Key partitionKey = Key.ofInt(getColumnName1(), i); // 创建分区键,值为i
      storage.put( // 执行Put操作
          Put.newBuilder() // 使用构建器
              .namespace(namespace) // 设置命名空间
              .table(getTableName()) // 设置表名
              .partitionKey(partitionKey) // 设置分区键
              .clusteringKey(clusteringKey) // 设置聚类键
              .blobValue(getColumnName6(), new byte[getLargeDataSizeInBytes()]) // 设置第六列为大对象数据
              .build()); // 构建Put对象
    }

    Scan scan = // 创建Scan操作,设置limit
        Scan.newBuilder().namespace(namespace).table(getTableName()).all().limit(limit).build(); // 构建Scan对象

    // Act // 执行操作
    List<Result> results = scanAll(scan); // 执行扫描获取结果

    // Assert // 断言结果
    assertThat(results.size()).isEqualTo(limit); // 验证结果数量为234

    Set<Integer> partitionKeys = new HashSet<>(); // 创建分区键集合
    for (int i = 0; i < limit; i++) { // 遍历每条结果
      partitionKeys.add(results.get(i).getInt(getColumnName1())); // 添加第一列值到集合
      assertThat(results.get(i).getInt(getColumnName4())).isEqualTo(1); // 验证第四列值为1
    }
    assertThat(partitionKeys.size()).isEqualTo(limit); // 验证分区键集合大小为234
    assertThat(partitionKeys).allMatch(i -> i >= 0 && i < recordCount); // 验证所有分区键值都在0-344范围内
  }

  private void populateRecords() { // 填充测试数据的私有方法
    List<Put> puts = preparePuts(); // 准备Put操作列表
    puts.forEach(p -> assertThatCode(() -> storage.put(p)).doesNotThrowAnyException()); // 逐个插入记录
  }

  private Get prepareGet(int pKey, int cKey) { // 准备Get操作的私有方法
    Key partitionKey = Key.ofInt(getColumnName1(), pKey); // 创建分区键
    Key clusteringKey = Key.ofInt(getColumnName4(), cKey); // 创建聚类键
    return Get.newBuilder() // 返回Get对象
        .namespace(namespace) // 设置命名空间
        .table(getTableName()) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .build(); // 构建Get对象
  }

  private List<Put> preparePuts() { // 准备Put操作列表的私有方法
    List<Put> puts = new ArrayList<>(); // 创建Put列表

    IntStream.range(0, 5) // 生成0到4的整数流(分区键)
        .forEach( // 对每个分区键值执行
            i ->
                IntStream.range(0, 3) // 生成0到2的整数流(聚类键)
                    .forEach( // 对每个聚类键值执行
                        j -> {
                          Key partitionKey = Key.ofInt(getColumnName1(), i); // 创建分区键
                          Key clusteringKey = Key.ofInt(getColumnName4(), j); // 创建聚类键
                          Put put = // 创建Put操作
                              Put.newBuilder() // 使用构建器
                                  .namespace(namespace) // 设置命名空间
                                  .table(getTableName()) // 设置表名
                                  .partitionKey(partitionKey) // 设置分区键
                                  .clusteringKey(clusteringKey) // 设置聚类键
                                  .textValue(getColumnName2(), Integer.toString(i + j)) // 设置第二列值为i+j的字符串
                                  .intValue(getColumnName3(), i + j) // 设置第三列值为i+j
                                  .booleanValue(getColumnName5(), j % 2 == 0) // 设置第五列值为j%2==0
                                  .build(); // 构建Put对象
                          puts.add(put); // 添加到列表
                        }));

    return puts; // 返回Put列表
  }

  private Delete prepareDelete(int pKey, int cKey) { // 准备Delete操作的私有方法
    Key partitionKey = Key.ofInt(getColumnName1(), pKey); // 创建分区键
    Key clusteringKey = Key.ofInt(getColumnName4(), cKey); // 创建聚类键
    return Delete.newBuilder() // 返回Delete对象
        .namespace(namespace) // 设置命名空间
        .table(getTableName()) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .build(); // 构建Delete对象
  }

  private List<Delete> prepareDeletes() { // 准备Delete操作列表的私有方法
    List<Delete> deletes = new ArrayList<>(); // 创建Delete列表

    IntStream.range(0, 5) // 生成0到4的整数流(分区键)
        .forEach( // 对每个分区键值执行
            i ->
                IntStream.range(0, 3) // 生成0到2的整数流(聚类键)
                    .forEach( // 对每个聚类键值执行
                        j -> {
                          Key partitionKey = Key.ofInt(getColumnName1(), i); // 创建分区键
                          Key clusteringKey = Key.ofInt(getColumnName4(), j); // 创建聚类键
                          Delete delete = // 创建Delete操作
                              Delete.newBuilder() // 使用构建器
                                  .namespace(namespace) // 设置命名空间
                                  .table(getTableName()) // 设置表名
                                  .partitionKey(partitionKey) // 设置分区键
                                  .clusteringKey(clusteringKey) // 设置聚类键
                                  .build(); // 构建Delete对象
                          deletes.add(delete); // 添加到列表
                        }));

    return deletes; // 返回Delete列表
  }

  private List<Result> scanAll(Scan scan) throws ExecutionException, IOException { // 执行扫描并获取所有结果的私有方法
    try (Scanner scanner = storage.scan(scan)) { // 执行扫描,使用try-with-resources自动关闭
      return scanner.all(); // 返回所有结果
    }
  }
}