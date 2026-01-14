package com.scalar.db.transaction.consensuscommit; // 定义包名，表示该类属于Consensus Commit事务机制的集成测试包

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于编写测试断言

import com.google.common.collect.ImmutableSet; // 导入Google Guava库的不可变集合类，用于创建不可修改的Set集合

import com.scalar.db.api.Consistency; // 导入一致性级别枚举，定义数据读取的一致性要求
import com.scalar.db.api.DistributedTransaction; // 导入分布式事务接口，提供事务操作的API
import com.scalar.db.api.DistributedTransactionAdmin; // 导入分布式事务管理接口，提供表和命名空间管理功能
import com.scalar.db.api.DistributedTransactionManager; // 导入分布式事务管理器接口，用于启动和管理事务
import com.scalar.db.api.Get; // 导入Get操作类，用于执行单行数据读取
import com.scalar.db.api.GetBuilder.BuildableGet; // 导入Get构建器接口，用于链式构建Get操作
import com.scalar.db.api.Put; // 导入Put操作类，用于执行单行数据写入
import com.scalar.db.api.Result; // 导入Result接口，表示查询操作返回的结果
import com.scalar.db.api.Scan; // 导入Scan操作类，用于执行范围扫描查询
import com.scalar.db.api.ScanBuilder.BuildableScanOrScanAllFromExisting; // 导入Scan构建器接口，用于链式构建Scan操作
import com.scalar.db.api.TableMetadata; // 导入表元数据接口，描述表的结构信息
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类，表示存储操作执行失败
import com.scalar.db.exception.transaction.TransactionException; // 导入事务异常类，表示事务操作失败
import com.scalar.db.io.Column; // 导入Column类，表示数据表中的列
import com.scalar.db.io.DataType; // 导入数据类型枚举，定义支持的数据类型
import com.scalar.db.io.Key; // 导入Key类，表示表的主键
import com.scalar.db.service.TransactionFactory; // 导入事务工厂类，用于创建事务管理器和事务管理接口
import java.util.Collections; // 导入Java集合工具类，用于创建不可修改的空集合
import java.util.List; // 导入List接口，表示有序集合
import java.util.Map; // 导入Map接口，表示键值对映射
import java.util.Optional; // 导入Optional类，用于包装可能为null的值
import java.util.Properties; // 导入Properties类，用于管理配置属性
import java.util.Set; // 导入Set接口，表示无序不重复集合
import org.junit.jupiter.api.AfterAll; // 导入JUnit5的AfterAll注解，标记在所有测试方法执行后运行的方法
import org.junit.jupiter.api.BeforeAll; // 导入JUnit5的BeforeAll注解，标记在所有测试方法执行前运行的方法
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记在每个测试方法执行前运行的方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.junit.jupiter.api.TestInstance; // 导入JUnit5的TestInstance注解，配置测试实例的生命周期

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 设置测试实例生命周期为PER_CLASS，即所有测试方法共享同一个测试实例
public abstract class ConsensusCommitWithIncludeMetadataEnabledIntegrationTestBase { // 抽象基类，用于测试Consensus Commit事务机制在启用元数据包含功能时的集成测试行为

  protected static final String TEST_NAME = "cc_inc_meta"; // 定义测试名称常量，用于标识该测试套件
  protected static final String NAMESPACE = "int_test_" + TEST_NAME; // 定义命名空间常量，用于隔离不同测试的数据
  protected static final String TABLE = "test_table"; // 定义表名常量，用于测试操作的表名
  protected static final String ACCOUNT_ID = "account_id"; // 定义账户ID列名常量，作为分区键
  protected static final String ACCOUNT_TYPE = "account_type"; // 定义账户类型列名常量，作为聚类键
  protected static final String BALANCE = "balance"; // 定义余额列名常量，作为普通列
  protected static final int INITIAL_BALANCE = 1000; // 定义初始余额常量，用于测试数据初始化
  protected static final TableMetadata TABLE_METADATA = // 定义表元数据常量，描述测试表的结构，包含三列：分区键、聚类键和普通列
      TableMetadata.newBuilder() // 开始构建表元数据
          .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列，数据类型为INT
          .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列，数据类型为INT
          .addColumn(BALANCE, DataType.INT) // 添加余额列，数据类型为INT
          .addPartitionKey(ACCOUNT_ID) // 设置账户ID为分区键
          .addClusteringKey(ACCOUNT_TYPE) // 设置账户类型为聚类键
          .build(); // 构建表元数据对象
  protected DistributedTransactionAdmin admin; // 声明分布式事务管理器接口，用于执行表和命名空间管理操作
  protected DistributedTransactionManager manager; // 声明分布式事务管理器接口，用于启动和管理事务
  protected String namespace; // 声明命名空间变量，存储当前测试使用的命名空间

  @BeforeAll // 标记在所有测试方法执行前运行的方法
  public void beforeAll() throws Exception { // 测试套件初始化方法，在所有测试执行前进行环境准备
    initialize(TEST_NAME); // 调用初始化方法，传递测试名称
    Properties properties = getProperties(TEST_NAME); // 获取测试配置属性，包含数据库连接信息等

    // Add testName as a coordinator namespace suffix // 添加测试名称作为协调器命名空间后缀，用于隔离不同测试的协调器表
    ConsensusCommitTestUtils.addSuffixToCoordinatorNamespace(properties, TEST_NAME); // 调用工具类方法为协调器命名空间添加后缀

    // Enable to include metadata // 启用元数据包含功能，使查询结果中包含事务元数据列
    properties.setProperty(ConsensusCommitConfig.INCLUDE_METADATA_ENABLED, "true"); // 设置配置属性启用元数据包含功能

    TransactionFactory factory = TransactionFactory.create(properties); // 根据配置属性创建事务工厂
    admin = factory.getTransactionAdmin(); // 从工厂获取事务管理器接口，用于管理表和命名空间
    namespace = getNamespace(); // 获取测试使用的命名空间
    createTables(); // 创建测试所需的表和协调器表
    manager = factory.getTransactionManager(); // 从工厂获取事务管理器接口，用于执行事务操作
  }

  protected void initialize(String testName) throws Exception {} // 初始化方法，子类可以重写此方法进行自定义初始化逻辑

  protected abstract Properties getProperties(String testName); // 抽象方法，子类必须实现以返回测试配置属性

  protected String getNamespace() { // 获取命名空间方法
    return NAMESPACE; // 返回预定义的命名空间常量
  }

  private void createTables() throws ExecutionException { // 创建表方法，用于初始化测试所需的表结构
    Map<String, String> options = getCreationOptions(); // 获取表创建选项，如表的存储配置
    admin.createCoordinatorTables(true, options); // 创建协调器表，true表示如果表已存在则不报错
    admin.createNamespace(namespace, true, options); // 创建命名空间，true表示如果命名空间已存在则不报错
    admin.createTable(namespace, TABLE, TABLE_METADATA, true, options); // 在指定命名空间创建测试表，true表示如果表已存在则不报错
  }

  protected Map<String, String> getCreationOptions() { // 获取创建选项方法
    return Collections.emptyMap(); // 返回空的选项映射，表示使用默认配置创建表
  }

  @BeforeEach // 标记在每个测试方法执行前运行的方法
  public void setUp() throws Exception { // 测试前置方法，在每个测试执行前清理测试数据
    admin.truncateTable(namespace, TABLE); // 清空测试表的所有数据，确保每个测试在干净的环境中运行
    admin.truncateCoordinatorTables(); // 清空协调器表的所有数据，确保事务元数据被重置
  }

  @AfterAll // 标记在所有测试方法执行后运行的方法
  public void afterAll() throws Exception { // 测试套件清理方法，在所有测试执行后进行资源清理
    dropTables(); // 删除测试创建的表和命名空间
    admin.close(); // 关闭事务管理器接口，释放相关资源
    manager.close(); // 关闭事务管理器接口，释放相关资源
  }

  private void dropTables() throws ExecutionException { // 删除表方法，用于清理测试创建的表结构
    admin.dropTable(namespace, TABLE); // 删除测试表
    admin.dropNamespace(namespace); // 删除命名空间
    admin.dropCoordinatorTables(); // 删除协调器表
  }

  @Test // 标记测试方法
  public void
      getTableMetadata_WhenIncludeMetadataIsEnabled_ShouldReturnCorrectMetadataWithTransactionMetadataColumns() // 测试方法：验证当启用元数据包含功能时，获取表元数据应返回包含事务元数据列的正确元数据
          throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备阶段：设置测试前置条件
    TableMetadata transactionTableMetadata = // 构建事务表元数据，包含原始表元数据和事务元数据列
        ConsensusCommitUtils.buildTransactionTableMetadata(TABLE_METADATA); // 调用工具类方法构建包含事务元数据的表元数据

    // Act // 执行阶段：执行被测试的操作
    TableMetadata tableMetadata = admin.getTableMetadata(namespace, TABLE); // 获取指定命名空间和表的元数据

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(tableMetadata).isEqualTo(transactionTableMetadata); // 断言获取的表元数据等于预期的事务表元数据
  }

  @Test // 标记测试方法
  public void scan_WithIncludeMetadataEnabled_ShouldReturnTransactionMetadataColumns() // 测试方法：验证Scan操作在启用元数据包含时应返回事务元数据列
      throws TransactionException { // 声明可能抛出事务异常
    selection_WithIncludeMetadataEnabled_ShouldReturnCorrectColumns(true, false); // 调用通用选择测试方法，参数true表示执行Scan操作，false表示不使用投影
  }

  @Test // 标记测试方法
  public void scan_WithIncludeMetadataEnabledAndProjections_ShouldReturnProjectedColumns() // 测试方法：验证Scan操作在启用元数据包含并使用投影时应返回指定的投影列
      throws TransactionException { // 声明可能抛出事务异常
    selection_WithIncludeMetadataEnabled_ShouldReturnCorrectColumns(true, true); // 调用通用选择测试方法，参数true表示执行Scan操作，true表示使用投影
  }

  @Test // 标记测试方法
  public void get_WithIncludeMetadataEnabled_ShouldReturnTransactionMetadataColumns() // 测试方法：验证Get操作在启用元数据包含时应返回事务元数据列
      throws TransactionException { // 声明可能抛出事务异常
    selection_WithIncludeMetadataEnabled_ShouldReturnCorrectColumns(false, false); // 调用通用选择测试方法，参数false表示执行Get操作，false表示不使用投影
  }

  @Test // 标记测试方法
  public void get_WithIncludeMetadataEnabledAndProjections_ShouldReturnProjectedColumns() // 测试方法：验证Get操作在启用元数据包含并使用投影时应返回指定的投影列
      throws TransactionException { // 声明可能抛出事务异常
    selection_WithIncludeMetadataEnabled_ShouldReturnCorrectColumns(false, true); // 调用通用选择测试方法，参数false表示执行Get操作，true表示使用投影
  }

  private void selection_WithIncludeMetadataEnabled_ShouldReturnCorrectColumns( // 私有方法：测试选择操作在启用元数据包含时是否返回正确的列
      boolean isScan, boolean hasProjections) throws TransactionException { // 参数isScan表示是否为Scan操作，hasProjections表示是否使用投影
    // Arrange // 准备阶段：设置测试前置条件
    Put put = // 构建Put操作对象，准备插入测试数据
        Put.newBuilder() // 开始构建Put操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 设置分区键，账户ID为0
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 设置聚类键，账户类型为0
            .intValue(BALANCE, INITIAL_BALANCE) // 设置余额列的值为初始余额
            .build(); // 构建Put操作对象
    DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务
    transaction.put(put); // 在事务中执行Put操作，插入测试数据
    transaction.commit(); // 提交事务，使数据持久化
    transaction = manager.start(); // 启动另一个事务用于查询
    Set<String> projections = // 定义投影列集合，指定查询需要返回的列
        ImmutableSet.of(ACCOUNT_ID, Attribute.BEFORE_PREFIX + BALANCE, Attribute.STATE); // 创建不可变集合，包含账户ID、修改前的余额前缀和事务状态

    // Act Assert // 执行和断言阶段：执行选择操作并验证结果
    Result result; // 声明结果变量，用于存储查询结果
    if (isScan) { // 判断是否为Scan操作
      // Perform a Scan // 执行Scan操作
      BuildableScanOrScanAllFromExisting scanBuilder = Scan.newBuilder(prepareScan(0, 0, 1)); // 创建Scan构建器，准备扫描账户ID为0、账户类型从0到1的数据
      if (hasProjections) { // 判断是否使用投影
        scanBuilder.projections(projections); // 设置投影列，只返回指定的列
      }
      List<Result> results = transaction.scan(scanBuilder.build()); // 执行Scan操作，获取结果列表
      assertThat(results.size()).isOne(); // 断言结果列表只包含一个结果
      result = results.get(0); // 获取第一个结果
    } else { // 否则为Get操作
      // Perform a Get // 执行Get操作
      BuildableGet getBuilder = Get.newBuilder(prepareGet(0, 0)); // 创建Get构建器，准备获取账户ID为0、账户类型为0的数据
      if (hasProjections) { // 判断是否使用投影
        getBuilder.projections(projections); // 设置投影列，只返回指定的列
      }
      Optional<Result> optionalResult = transaction.get(getBuilder.build()); // 执行Get操作，获取Optional包装的结果
      assertThat(optionalResult).isPresent(); // 断言结果存在
      result = optionalResult.get(); // 从Optional中获取结果对象
    }
    transaction.commit(); // 提交事务，完成查询操作

    // Assert the actual result // 断言实际结果
    TableMetadata transactionTableMetadata = // 构建事务表元数据，用于验证返回的列
        ConsensusCommitUtils.buildTransactionTableMetadata(TABLE_METADATA); // 调用工具类方法构建包含事务元数据的表元数据
    if (hasProjections) { // 判断是否使用投影
      assertThat(result.getContainedColumnNames()).isEqualTo(projections); // 断言结果包含的列名等于投影列集合
    } else { // 否则未使用投影
      assertThat(result.getContainedColumnNames().size()) // 断言结果包含的列名数量
          .isEqualTo(transactionTableMetadata.getColumnNames().size()); // 等于事务表元数据的列名数量
    }
    for (Column<?> column : result.getColumns().values()) { // 遍历结果中的所有列
      assertThat(column.getName()).isIn(transactionTableMetadata.getColumnNames()); // 断言列名在事务表元数据的列名集合中
      assertThat(column.getDataType()) // 断言列的数据类型
          .isEqualTo(transactionTableMetadata.getColumnDataType(column.getName())); // 等于事务表元数据中该列的数据类型
    }
  }

  protected Get prepareGet(int id, int type) { // 准备Get操作方法，用于构建Get对象
    Key partitionKey = Key.ofInt(ACCOUNT_ID, id); // 创建分区键，账户ID为参数id
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, type); // 创建聚类键，账户类型为参数type
    return Get.newBuilder() // 开始构建Get操作
        .namespace(namespace) // 设置命名空间
        .table(TABLE) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
        .build(); // 构建Get操作对象
  }

  protected Scan prepareScan(int id, int fromType, int toType) { // 准备Scan操作方法，用于构建Scan对象
    Key partitionKey = Key.ofInt(ACCOUNT_ID, id); // 创建分区键，账户ID为参数id
    return Scan.newBuilder() // 开始构建Scan操作
        .namespace(namespace) // 设置命名空间
        .table(TABLE) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
        .start(Key.ofInt(ACCOUNT_TYPE, fromType)) // 设置扫描起始位置，账户类型为参数fromType
        .end(Key.ofInt(ACCOUNT_TYPE, toType)) // 设置扫描结束位置，账户类型为参数toType
        .build(); // 构建Scan操作对象
  }
}