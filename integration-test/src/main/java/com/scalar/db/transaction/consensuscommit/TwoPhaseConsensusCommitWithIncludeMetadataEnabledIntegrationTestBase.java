package com.scalar.db.transaction.consensuscommit; // 定义包名，该包包含两阶段提交共识提交相关的集成测试基类

import static org.assertj.core.api.Assertions.assertThat; // 导入断言工具库，用于在测试中验证结果

import com.google.common.collect.ImmutableSet; // 导入Google Guava的不可变集合工具，用于创建不可变的Set集合

import com.scalar.db.api.Consistency; // 导入一致性级别枚举，用于指定读写操作的一致性要求
import com.scalar.db.api.DistributedTransactionAdmin; // 导入分布式事务管理器接口，用于管理分布式事务的元数据
import com.scalar.db.api.Get; // 导入Get操作类，用于执行单行读取操作
import com.scalar.db.api.GetBuilder; // 导入Get构建器，用于构建Get操作对象
import com.scalar.db.api.Put; // 导入Put操作类，用于执行单行写入操作
import com.scalar.db.api.Result; // 导入结果类，表示数据库查询返回的结果
import com.scalar.db.api.Scan; // 导入Scan操作类，用于执行范围扫描操作
import com.scalar.db.api.ScanBuilder; // 导入Scan构建器，用于构建Scan操作对象
import com.scalar.db.api.TableMetadata; // 导入表元数据类，描述表的结构信息
import com.scalar.db.api.TwoPhaseCommitTransaction; // 导入两阶段提交事务接口，用于执行两阶段提交协议的事务操作
import com.scalar.db.api.TwoPhaseCommitTransactionManager; // 导入两阶段提交事务管理器接口，用于创建和管理两阶段提交事务
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常，表示存储操作执行过程中发生的错误
import com.scalar.db.exception.transaction.TransactionException; // 导入事务异常，表示事务操作过程中发生的错误
import com.scalar.db.io.Column; // 导入列类，表示数据库表中的列及其值
import com.scalar.db.io.DataType; // 导入数据类型枚举，定义支持的数据类型
import com.scalar.db.io.Key; // 导入键类，表示数据库表的分区键或聚簇键
import com.scalar.db.service.TransactionFactory; // 导入事务工厂类，用于创建事务管理器和事务管理器实例
import java.util.Collections; // 导入Java集合工具类，用于创建不可修改的空集合
import java.util.List; // 导入List接口，用于表示有序的元素集合
import java.util.Map; // 导入Map接口，用于表示键值对映射
import java.util.Optional; // 导入Optional类，用于包装可能为null的值，避免空指针异常
import java.util.Properties; // 导入Properties类，用于管理配置属性
import java.util.Set; // 导入Set接口，用于表示不重复的元素集合
import org.junit.jupiter.api.AfterAll; // 导入JUnit5的AfterAll注解，标记在所有测试方法执行后运行的方法
import org.junit.jupiter.api.BeforeAll; // 导入JUnit5的BeforeAll注解，标记在所有测试方法执行前运行的方法
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记在每个测试方法执行前运行的方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.junit.jupiter.api.TestInstance; // 导入JUnit5的TestInstance注解，用于配置测试实例的生命周期

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 设置测试实例的生命周期为每个测试类一个实例，而非每个测试方法一个实例
public abstract class TwoPhaseConsensusCommitWithIncludeMetadataEnabledIntegrationTestBase { // 抽象基类，用于测试两阶段提交共识提交协议在启用元数据包含功能时的集成行为，验证事务元数据列是否正确返回

  protected static final String TEST_NAME = "2pcc_inc_meta"; // 定义测试名称常量，用于标识当前测试场景，区分不同的集成测试
  protected static final String NAMESPACE = "int_test_" + TEST_NAME; // 定义命名空间常量，用于隔离不同测试的数据，避免测试间相互干扰
  protected static final String TABLE = "test_table"; // 定义表名常量，指定测试使用的表名称
  protected static final String ACCOUNT_ID = "account_id"; // 定义账户ID列名常量，作为表的分区键，用于唯一标识账户
  protected static final String ACCOUNT_TYPE = "account_type"; // 定义账户类型列名常量，作为表的聚簇键，用于区分同一账户的不同类型
  protected static final String BALANCE = "balance"; // 定义余额列名常量，用于存储账户的余额信息
  protected static final int INITIAL_BALANCE = 1000; // 定义初始余额常量，设置账户的默认初始余额为1000
  protected static final TableMetadata TABLE_METADATA = // 定义表元数据常量，描述测试表的结构，包括列定义和键配置
      TableMetadata.newBuilder() // 创建表元数据构建器，用于逐步构建表的结构定义
          .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列，数据类型为整数，作为表的列之一
          .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列，数据类型为整数，作为表的列之一
          .addColumn(BALANCE, DataType.INT) // 添加余额列，数据类型为整数，作为表的列之一
          .addPartitionKey(ACCOUNT_ID) // 将账户ID列设置为分区键，用于数据分片和路由
          .addClusteringKey(ACCOUNT_TYPE) // 将账户类型列设置为聚簇键，用于同一分区内的数据排序
          .build(); // 构建表元数据对象，完成表结构定义
  protected DistributedTransactionAdmin admin; // 声明分布式事务管理器实例，用于创建和管理协调器表、命名空间和用户表
  protected TwoPhaseCommitTransactionManager manager; // 声明两阶段提交事务管理器实例，用于创建和执行两阶段提交事务
  protected String namespace; // 声明命名空间变量，存储当前测试使用的命名空间名称

  @BeforeAll // 标记在所有测试方法执行前运行的方法，用于初始化测试环境
  public void beforeAll() throws Exception { // 在所有测试开始前执行，初始化事务管理器和测试表
    initialize(TEST_NAME); // 调用初始化方法，执行测试特定的初始化逻辑，可由子类重写
    Properties properties = getProperties(TEST_NAME); // 获取测试配置属性，包含数据库连接信息和事务配置

    // Add testName as a coordinator namespace suffix // 将测试名称作为协调器命名空间的后缀，避免不同测试间的协调器表冲突
    ConsensusCommitTestUtils.addSuffixToCoordinatorNamespace(properties, TEST_NAME); // 调用工具方法，在协调器命名空间后添加测试名称后缀

    // Enable to include metadata // 启用元数据包含功能，使查询结果中包含事务元数据列
    properties.setProperty(ConsensusCommitConfig.INCLUDE_METADATA_ENABLED, "true"); // 设置配置属性，启用元数据包含功能

    TransactionFactory factory = TransactionFactory.create(properties); // 根据配置属性创建事务工厂，用于生产事务管理器和管理器实例
    admin = factory.getTransactionAdmin(); // 从工厂获取分布式事务管理器，用于管理表和命名空间
    namespace = getNamespace(); // 获取当前测试使用的命名空间名称
    createTables(); // 创建测试所需的表，包括协调器表、命名空间和用户表
    manager = factory.getTwoPhaseCommitTransactionManager(); // 从工厂获取两阶段提交事务管理器，用于执行事务操作
  }

  protected void initialize(String testName) throws Exception {} // 初始化方法，供子类重写以执行特定的初始化逻辑，默认为空实现

  protected abstract Properties getProperties(String testName); // 抽象方法，要求子类提供测试配置属性，包含数据库连接和事务配置信息

  protected String getNamespace() { // 获取命名空间方法，返回当前测试使用的命名空间名称
    return NAMESPACE; // 返回预定义的命名空间常量
  }

  private void createTables() throws ExecutionException { // 创建表方法，在测试前创建所需的协调器表、命名空间和用户表
    Map<String, String> options = getCreationOptions(); // 获取表创建选项，可由子类重写以提供自定义创建选项
    admin.createCoordinatorTables(true, options); // 创建协调器表，第一个参数true表示如果表已存在则不报错，第二个参数为创建选项
    admin.createNamespace(namespace, true, options); // 创建命名空间，第一个参数true表示如果命名空间已存在则不报错，第二个参数为创建选项
    admin.createTable(namespace, TABLE, TABLE_METADATA, true, options); // 创建用户表，指定命名空间、表名、表元数据，第一个参数true表示如果表已存在则不报错，第二个参数为创建选项
  }

  protected Map<String, String> getCreationOptions() { // 获取创建选项方法，返回表创建时的配置选项
    return Collections.emptyMap(); // 返回空的不可变映射，表示使用默认的表创建选项
  }

  @BeforeEach // 标记在每个测试方法执行前运行的方法，用于清理测试数据
  public void setUp() throws Exception { // 在每个测试开始前执行，清空表数据以确保测试独立性
    admin.truncateTable(namespace, TABLE); // 清空用户表中的所有数据，确保每个测试开始时表为空
    admin.truncateCoordinatorTables(); // 清空协调器表中的所有数据，确保每个测试开始时协调器表为空
  }

  @AfterAll // 标记在所有测试方法执行后运行的方法，用于清理测试环境
  public void afterAll() throws Exception { // 在所有测试结束后执行，删除创建的表并关闭管理器
    dropTables(); // 调用删除表方法，删除测试期间创建的所有表
    admin.close(); // 关闭分布式事务管理器，释放相关资源
    manager.close(); // 关闭两阶段提交事务管理器，释放相关资源
  }

  private void dropTables() throws ExecutionException { // 删除表方法，在测试后删除所有创建的表
    admin.dropTable(namespace, TABLE); // 删除用户表，释放存储空间
    admin.dropNamespace(namespace); // 删除命名空间，释放存储空间
    admin.dropCoordinatorTables(); // 删除协调器表，释放存储空间
  }

  @Test // 标记测试方法，验证在启用元数据包含功能时，Scan操作是否返回事务元数据列
  public void scan_WithIncludeMetadataEnabled_ShouldReturnTransactionMetadataColumns() // 测试方法，验证Scan操作在启用元数据包含时是否正确返回事务元数据列
      throws TransactionException { // 声明可能抛出事务异常
    selection_WithIncludeMetadataEnabled_ShouldReturnCorrectColumns(true, false); // 调用通用验证方法，第一个参数true表示执行Scan操作，第二个参数false表示不使用投影
  }

  @Test // 标记测试方法，验证在启用元数据包含功能并使用投影时，Scan操作是否返回投影的列
  public void scan_WithIncludeMetadataEnabledAndProjections_ShouldReturnProjectedColumns() // 测试方法，验证Scan操作在启用元数据包含并使用投影时是否正确返回投影的列
      throws TransactionException { // 声明可能抛出事务异常
    selection_WithIncludeMetadataEnabled_ShouldReturnCorrectColumns(true, true); // 调用通用验证方法，第一个参数true表示执行Scan操作，第二个参数true表示使用投影
  }

  @Test // 标记测试方法，验证在启用元数据包含功能时，Get操作是否返回事务元数据列
  public void get_WithIncludeMetadataEnabled_ShouldReturnTransactionMetadataColumns() // 测试方法，验证Get操作在启用元数据包含时是否正确返回事务元数据列
      throws TransactionException { // 声明可能抛出事务异常
    selection_WithIncludeMetadataEnabled_ShouldReturnCorrectColumns(false, false); // 调用通用验证方法，第一个参数false表示执行Get操作，第二个参数false表示不使用投影
  }

  @Test // 标记测试方法，验证在启用元数据包含功能并使用投影时，Get操作是否返回投影的列
  public void get_WithIncludeMetadataEnabledAndProjections_ShouldReturnProjectedColumns() // 测试方法，验证Get操作在启用元数据包含并使用投影时是否正确返回投影的列
      throws TransactionException { // 声明可能抛出事务异常
    selection_WithIncludeMetadataEnabled_ShouldReturnCorrectColumns(false, true); // 调用通用验证方法，第一个参数false表示执行Get操作，第二个参数true表示使用投影
  }

  private void selection_WithIncludeMetadataEnabled_ShouldReturnCorrectColumns( // 私有方法，验证在启用元数据包含功能时，选择操作（Scan或Get）是否返回正确的列
      boolean isScan, boolean hasProjections) throws TransactionException { // 参数isScan表示是否执行Scan操作，hasProjections表示是否使用投影
    // Arrange // 准备测试数据和环境
    Put put = // 创建Put操作对象，用于插入测试数据
        Put.newBuilder() // 创建Put构建器
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 设置分区键，账户ID为0
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 设置聚簇键，账户类型为0
            .intValue(BALANCE, INITIAL_BALANCE) // 设置余额列的值为初始余额1000
            .build(); // 构建Put操作对象
    TwoPhaseCommitTransaction transaction = manager.start(); // 启动一个两阶段提交事务
    transaction.put(put); // 执行Put操作，插入测试数据
    transaction.prepare(); // 执行准备阶段，锁定资源并写入准备记录
    transaction.validate(); // 执行验证阶段，检查事务状态
    transaction.commit(); // 执行提交阶段，完成事务提交
    transaction = manager.start(); // 启动另一个两阶段提交事务，用于读取数据
    Set<String> projections = // 创建投影集合，指定需要查询的列
        ImmutableSet.of(ACCOUNT_ID, Attribute.BEFORE_PREFIX + BALANCE, Attribute.STATE); // 包含账户ID、修改前的余额前缀+余额、事务状态

    // Act Assert // 执行操作并验证结果
    Result result; // 声明结果变量，用于存储查询结果
    if (isScan) { // 如果isScan为true，则执行Scan操作
      // Perform a Scan // 执行Scan操作
      ScanBuilder.BuildableScanOrScanAllFromExisting scanBuilder = // 创建Scan构建器
          Scan.newBuilder(prepareScan(0, 0, 1)); // 准备Scan操作，扫描账户ID为0、账户类型从0到1的数据
      if (hasProjections) { // 如果使用投影
        scanBuilder.projections(projections); // 设置投影列，只查询指定的列
      }
      List<Result> results = transaction.scan(scanBuilder.build()); // 执行Scan操作，获取结果列表
      assertThat(results.size()).isOne(); // 验证结果列表只包含一个结果
      result = results.get(0); // 获取第一个结果
    } else { // 如果isScan为false，则执行Get操作
      // Perform a Get // 执行Get操作
      GetBuilder.BuildableGet getBuilder = // 创建Get构建器
          Get.newBuilder(prepareGet(0, 0)); // 准备Get操作，查询账户ID为0、账户类型为0的数据
      if (hasProjections) { // 如果使用投影
        getBuilder.projections(projections); // 设置投影列，只查询指定的列
      }
      Optional<Result> optionalResult = transaction.get(getBuilder.build()); // 执行Get操作，获取Optional包装的结果
      assertThat(optionalResult).isPresent(); // 验证结果存在
      result = optionalResult.get(); // 获取结果对象
    }
    transaction.prepare(); // 执行准备阶段，锁定资源并写入准备记录
    transaction.validate(); // 执行验证阶段，检查事务状态
    transaction.commit(); // 执行提交阶段，完成事务提交

    // Assert the actual result // 验证实际结果
    TableMetadata transactionTableMetadata = // 获取事务表元数据，包含事务元数据列
        ConsensusCommitUtils.buildTransactionTableMetadata(TABLE_METADATA); // 根据原始表元数据构建事务表元数据
    if (hasProjections) { // 如果使用了投影
      assertThat(result.getContainedColumnNames()).isEqualTo(projections); // 验证结果中包含的列名与投影集合完全一致
    } else { // 如果没有使用投影
      assertThat(result.getContainedColumnNames().size()) // 验证结果中包含的列数
          .isEqualTo(transactionTableMetadata.getColumnNames().size()); // 与事务表元数据中的列数相等
    }
    for (Column<?> column : result.getColumns().values()) { // 遍历结果中的所有列
      assertThat(column.getName()).isIn(transactionTableMetadata.getColumnNames()); // 验证列名存在于事务表元数据的列名集合中
      assertThat(column.getDataType()) // 验证列的数据类型
          .isEqualTo(transactionTableMetadata.getColumnDataType(column.getName())); // 与事务表元数据中该列的数据类型相等
    }
  }

  protected Get prepareGet(int id, int type) { // 准备Get操作方法，根据账户ID和账户类型构建Get操作
    Key partitionKey = Key.ofInt(ACCOUNT_ID, id); // 创建分区键，账户ID为参数id
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, type); // 创建聚簇键，账户类型为参数type
    return Get.newBuilder() // 创建Get构建器
        .namespace(namespace) // 设置命名空间
        .table(TABLE) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚簇键
        .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性，确保读取最新数据
        .build(); // 构建Get操作对象
  }

  protected Scan prepareScan(int id, int fromType, int toType) { // 准备Scan操作方法，根据账户ID和账户类型范围构建Scan操作
    Key partitionKey = Key.ofInt(ACCOUNT_ID, id); // 创建分区键，账户ID为参数id
    return Scan.newBuilder() // 创建Scan构建器
        .namespace(namespace) // 设置命名空间
        .table(TABLE) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性，确保读取最新数据
        .start(Key.ofInt(ACCOUNT_TYPE, fromType)) // 设置扫描起始位置，账户类型为参数fromType
        .end(Key.ofInt(ACCOUNT_TYPE, toType)) // 设置扫描结束位置，账户类型为参数toType
        .build(); // 构建Scan操作对象
  }
} // 类定义结束
