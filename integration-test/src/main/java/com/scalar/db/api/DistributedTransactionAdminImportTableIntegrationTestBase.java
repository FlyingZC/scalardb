package com.scalar.db.api; // 分布式事务API包，包含ScalarDB的核心接口定义

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于测试断言
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ的异常断言静态方法

import com.scalar.db.api.DistributedStorageAdminImportTableIntegrationTestBase.TestData; // 导入存储层导入表测试基类的测试数据内部类
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类
import com.scalar.db.exception.transaction.TransactionException; // 导入事务异常类
import com.scalar.db.io.Column; // 导入列数据类
import com.scalar.db.io.DataType; // 导入数据类型枚举
import com.scalar.db.service.TransactionFactory; // 导入事务工厂类，用于创建事务管理器和管理员
import java.util.ArrayList; // 导入ArrayList动态数组类
import java.util.Collections; // 导入Collections工具类
import java.util.HashSet; // 导入HashSet集合类
import java.util.List; // 导入List接口
import java.util.Map; // 导入Map接口
import java.util.Optional; // 导入Optional容器类，用于可能为null的值
import java.util.Properties; // 导入Properties配置类
import java.util.Set; // 导入Set接口
import java.util.stream.Collectors; // 导入Collectors流收集器工具类
import org.junit.jupiter.api.AfterAll; // 导入JUnit5的AfterAll注解，用于所有测试方法执行后
import org.junit.jupiter.api.AfterEach; // 导入JUnit5的AfterEach注解，用于每个测试方法执行后
import org.junit.jupiter.api.BeforeAll; // 导入JUnit5的BeforeAll注解，用于所有测试方法执行前
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，用于每个测试方法执行前
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.junit.jupiter.api.TestInstance; // 导入JUnit5的TestInstance注解，配置测试实例生命周期
import org.slf4j.Logger; // 导入SLF4J日志接口
import org.slf4j.LoggerFactory; // 导入SLF4J日志工厂类

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 设置测试实例生命周期为每个测试类一个实例，允许在BeforeAll和AfterAll中使用非静态方法
public abstract class DistributedTransactionAdminImportTableIntegrationTestBase { // 分布式事务管理员导入表集成测试基类，提供导入外部数据库表到ScalarDB事务层的测试框架
  private static final Logger logger = // 声明SLF4J日志记录器，用于记录测试过程中的信息和异常
      LoggerFactory.getLogger(DistributedTransactionAdminImportTableIntegrationTestBase.class); // 通过工厂方法获取当前类的日志记录器实例

  private static final String TEST_NAME = "tx_import"; // 定义测试名称常量，用于标识本次测试的用途
  private static final String NAMESPACE_BASE_NAME = "int_test_"; // 定义命名空间基础名称常量，用于创建测试命名空间
  private final List<TestData> testDataList = new ArrayList<>(); // 声明测试数据列表，用于存储所有测试表的元数据和插入/获取操作

  protected DistributedTransactionAdmin admin; // 声明分布式事务管理员实例，用于执行表导入、命名空间管理等管理操作
  protected DistributedTransactionManager manager; // 声明分布式事务管理器实例，用于执行事务操作（插入、查询等）
  protected String namespace; // 声明测试命名空间字符串，用于隔离不同测试的数据

  @BeforeAll // 标注在所有测试方法执行前运行的方法
  public void beforeAll() throws Exception { // 测试类初始化方法，在所有测试执行前调用，用于设置测试环境
    String testName = getTestName(); // 获取测试名称，用于生成唯一的命名空间
    initialize(testName); // 调用子类实现的初始化方法，执行特定的环境配置
    namespace = getNamespaceBaseName() + testName; // 组合命名空间基础名称和测试名称，生成完整的命名空间标识符
  }

  protected void initialize(String testName) throws Exception {} // 初始化方法模板，子类可重写以执行特定的初始化逻辑，如创建外部数据库表

  protected String getTestName() { // 获取测试名称的方法，返回默认的测试名称常量
    return TEST_NAME; // 返回预定义的测试名称
  }

  protected abstract Properties getProperties(String testName); // 抽象方法，子类必须实现，返回ScalarDB的配置属性，用于创建事务工厂

  protected String getNamespaceBaseName() { // 获取命名空间基础名称的方法，返回预定义的基础名称
    return NAMESPACE_BASE_NAME; // 返回预定义的命名空间基础名称
  }

  protected Map<String, String> getCreationOptions() { // 获取创建选项的方法，返回空Map表示使用默认创建选项
    return Collections.emptyMap(); // 返回不可变的空Map，子类可重写以提供特定的创建选项
  }

  private void dropTable() throws Exception { // 删除表的方法，用于测试后清理所有创建的表和命名空间
    for (TestData testData : testDataList) { // 遍历所有测试数据
      if (!testData.isImportableTable()) { // 判断当前表是否为不可导入的表
        dropNonImportableTable(testData.getTableName()); // 调用子类实现的方法，删除不可导入的外部数据库表
      } else { // 如果是可导入的表
        admin.dropTable(namespace, getImportedTableName(testData.getTableName())); // 通过管理员删除已导入到ScalarDB的表
      }
    }
    if (!admin.namespaceExists(namespace)) { // 检查命名空间是否存在
      // Create metadata to be able to delete the namespace using the Admin // 如果命名空间不存在，需要先创建元数据才能删除
      admin.repairNamespace(namespace, getCreationOptions()); // 修复命名空间的元数据，使其可以被正确删除
    }
    admin.dropNamespace(namespace); // 删除整个测试命名空间
    admin.dropCoordinatorTables(); // 删除协调器表，这些表用于分布式事务协调
  }

  protected String getImportedTableName(String table) { // 获取导入后表名的方法，子类可重写以实现表名转换逻辑
    return table; // 默认返回原始表名，不进行转换
  }

  @BeforeEach // 标注在每个测试方法执行前运行的方法
  protected void setUp() throws Exception { // 每个测试方法的设置方法，用于初始化测试所需的管理员和管理器实例
    TransactionFactory factory = TransactionFactory.create(getProperties(TEST_NAME)); // 使用配置属性创建事务工厂
    admin = factory.getTransactionAdmin(); // 从工厂获取分布式事务管理员实例
    manager = factory.getTransactionManager(); // 从工厂获取分布式事务管理器实例
    admin.createCoordinatorTables(true); // 创建协调器表，true参数表示如果表已存在则不报错
  }

  @AfterEach // 标注在每个测试方法执行后运行的方法
  protected void afterEach() { // 每个测试方法的清理方法，用于删除测试创建的表和关闭资源
    try { // 尝试执行清理操作
      dropTable(); // 调用dropTable方法删除所有测试表和命名空间
    } catch (Exception e) { // 捕获清理过程中的异常
      logger.warn("Failed to drop table", e); // 记录警告日志，不中断测试流程
    }

    try { // 尝试关闭管理员资源
      if (admin != null) { // 检查管理员实例是否不为null
        admin.close(); // 关闭管理员实例，释放资源
      }
    } catch (Exception e) { // 捕获关闭过程中的异常
      logger.warn("Failed to close admin", e); // 记录警告日志，不中断测试流程
    }
  }

  @AfterAll // 标注在所有测试方法执行后运行的方法
  protected void afterAll() throws Exception {} // 测试类清理方法模板，当前为空实现，子类可重写以执行额外的清理逻辑

  protected abstract List<TestData> createExistingDatabaseWithAllDataTypes() throws Exception; // 抽象方法，子类必须实现，创建包含所有数据类型的外部数据库表并返回测试数据列表

  protected abstract void dropNonImportableTable(String table) throws Exception; // 抽象方法，子类必须实现，删除不可导入的外部数据库表

  @Test // 标注测试方法
  public void importTable_ShouldWorkProperly() throws Exception { // 主测试方法，验证导入表功能在各种场景下的正确性
    // Arrange // 准备阶段：创建测试数据
    testDataList.addAll(createExistingDatabaseWithAllDataTypes()); // 调用子类方法创建包含所有数据类型的测试表并添加到测试数据列表

    // Act Assert // 执行和断言阶段：验证每种表的导入行为
    for (TestData testData : testDataList) { // 遍历所有测试数据
      if (!testData.isImportableTable()) { // 判断是否为不可导入的表
        importTable_ForNonImportableTable_ShouldThrowIllegalArgumentException( // 调用验证方法，确保不可导入表会抛出异常
            testData.getTableName()); // 传入表名
      } else { // 如果是可导入的表
        importTable_ForImportableTable_ShouldImportProperly( // 调用验证方法，确保可导入表能正确导入
            testData.getTableName(), // 传入表名
            testData.getOverrideColumnsType(), // 传入列类型覆盖映射
            testData.getTableMetadata()); // 传入预期的表元数据
      }
    }
    importTable_ForNonExistingTable_ShouldThrowIllegalArgumentException(); // 验证导入不存在的表会抛出异常
    importTable_ForImportedTable_ShouldInsertThenGetCorrectly(); // 验证导入的表可以正常插入和查询数据
  }

  @Test // 标注测试方法
  public void importTable_ForUnsupportedDatabase_ShouldThrowUnsupportedOperationException() // 测试导入不支持的数据库表时应抛出异常
      throws ExecutionException { // 声明可能抛出执行异常
    // Act Assert // 执行和断言阶段
    assertThatThrownBy(() -> admin.importTable(namespace, "unsupported_db", getCreationOptions())) // 验证调用importTable方法时抛出异常
        .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
  }

  private void importTable_ForImportableTable_ShouldImportProperly( // 验证可导入表能正确导入的方法
      String table, Map<String, DataType> overrideColumnsType, TableMetadata metadata) // 参数：表名、列类型覆盖映射、预期元数据
      throws ExecutionException { // 声明可能抛出执行异常
    // Act // 执行阶段：调用导入表方法
    admin.importTable(namespace, table, getCreationOptions(), overrideColumnsType); // 调用管理员导入表，传入命名空间、表名、创建选项和列类型覆盖映射

    // Assert // 断言阶段：验证导入结果
    assertThat(admin.namespaceExists(namespace)).isTrue(); // 断言命名空间已存在
    assertThat(admin.tableExists(namespace, getImportedTableName(table))).isTrue(); // 断言导入后的表已存在
    assertThat(admin.getTableMetadata(namespace, getImportedTableName(table))).isEqualTo(metadata); // 断言导入表的元数据与预期一致
  }

  private void importTable_ForNonImportableTable_ShouldThrowIllegalArgumentException(String table) { // 验证导入不可导入表会抛出异常的方法
    // Act Assert // 执行和断言阶段
    assertThatThrownBy(() -> admin.importTable(namespace, table, getCreationOptions())) // 验证调用importTable方法时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型为IllegalArgumentException
  }

  private void importTable_ForNonExistingTable_ShouldThrowIllegalArgumentException() { // 验证导入不存在的表会抛出异常的方法
    // Act Assert // 执行和断言阶段
    assertThatThrownBy( // 验证调用importTable方法时抛出异常
            () -> admin.importTable(namespace, "non-existing-table", getCreationOptions())) // 尝试导入不存在的表
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型为IllegalArgumentException
  }

  private void importTable_ForImportedTable_ShouldInsertThenGetCorrectly() // 验证导入的表可以正常插入和查询数据的方法
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：构建插入和查询操作
    List<Insert> inserts = // 声明插入操作列表
        testDataList.stream() // 从测试数据列表创建流
            .filter(TestData::isImportableTable) // 过滤出可导入的表
            .map(td -> td.getInsert(namespace, getImportedTableName(td.getTableName()))) // 映射每个测试数据为插入操作
            .collect(Collectors.toList()); // 收集为列表
    List<Get> gets = // 声明查询操作列表
        testDataList.stream() // 从测试数据列表创建流
            .filter(TestData::isImportableTable) // 过滤出可导入的表
            .map(td -> td.getGet(namespace, getImportedTableName(td.getTableName()))) // 映射每个测试数据为查询操作
            .collect(Collectors.toList()); // 收集为列表

    // Act // 执行阶段：执行插入和查询操作
    DistributedTransaction tx = manager.start(); // 启动一个新的事务
    for (Insert insert : inserts) { // 遍历所有插入操作
      tx.insert(insert); // 在事务中执行插入操作
    }
    tx.commit(); // 提交事务，使插入操作生效

    List<Optional<Result>> results = new ArrayList<>(); // 声明查询结果列表
    tx = manager.start(); // 启动一个新的事务
    for (Get get : gets) { // 遍历所有查询操作
      results.add(tx.get(get)); // 在事务中执行查询操作并将结果添加到结果列表
    }
    tx.commit(); // 提交事务，完成查询

    // Assert // 断言阶段：验证查询结果与插入数据一致
    for (int i = 0; i < results.size(); i++) { // 遍历所有查询结果
      Insert insert = inserts.get(i); // 获取对应的插入操作
      Optional<Result> optResult = results.get(i); // 获取可选的查询结果

      assertThat(optResult).isPresent(); // 断言查询结果存在
      Result result = optResult.get(); // 获取实际的查询结果
      Set<String> actualColumnNamesWithoutKeys = new HashSet<>(result.getContainedColumnNames()); // 创建包含所有列名的集合
      actualColumnNamesWithoutKeys.removeAll( // 从集合中移除分区键列名
          insert.getPartitionKey().getColumns().stream() // 获取分区键列的流
              .map(Column::getName) // 映射列为列名
              .collect(Collectors.toSet())); // 收集为集合

      assertThat(actualColumnNamesWithoutKeys) // 断言非键列名集合
          .containsExactlyInAnyOrderElementsOf(insert.getColumns().keySet()); // 与插入操作中的非键列名完全一致（顺序无关）
      result.getColumns().entrySet().stream() // 获取结果列的条目流
          .filter( // 过滤条件
              e -> {
                // Filter partition key columns // 过滤掉分区键列
                return !insert.getPartitionKey().getColumns().contains(e.getValue()); // 检查当前列是否不是分区键列
              })
          .forEach( // 对每个非键列执行断言
              entry ->
                  // Assert each result column is equal to the column inserted with the put // 断言每个结果列与插入的列值相等
                  assertThat(entry.getValue()).isEqualTo(insert.getColumns().get(entry.getKey()))); // 比较结果列值与插入列值
    }
  }
}