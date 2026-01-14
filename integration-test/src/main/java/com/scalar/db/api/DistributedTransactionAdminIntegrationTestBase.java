package com.scalar.db.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.common.util.concurrent.Uninterruptibles;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.exception.transaction.TransactionException;
import com.scalar.db.io.DataType;
import com.scalar.db.io.Key;
import com.scalar.db.service.TransactionFactory;
import com.scalar.db.util.AdminTestUtils;
import com.scalar.db.util.TimeRelatedColumnEncodingUtils;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public abstract class DistributedTransactionAdminIntegrationTestBase { // 分布式事务管理员集成测试的抽象基类，提供针对各种存储后端的事务管理功能测试套件
  private static final Logger logger =
      LoggerFactory.getLogger(DistributedTransactionAdminIntegrationTestBase.class); // 日志记录器，用于记录测试过程中的警告和错误信息

  protected static final String NAMESPACE_BASE_NAME = "int_test_"; // 命名空间的基础名称前缀，用于创建测试专用的命名空间
  protected static final String TABLE1 = "test_table1"; // 测试表1的名称常量
  protected static final String TABLE2 = "test_table2"; // 测试表2的名称常量
  protected static final String TABLE3 = "test_table3"; // 测试表3的名称常量
  protected static final String TABLE4 = "test_table4"; // 测试表4的名称常量，用于临时测试场景
  protected static final String COL_NAME1 = "c1"; // 列名1常量，用于测试表的列定义
  protected static final String COL_NAME2 = "c2"; // 列名2常量，用于测试表的列定义
  protected static final String COL_NAME3 = "c3"; // 列名3常量，用于测试表的列定义
  protected static final String COL_NAME4 = "c4"; // 列名4常量，用于测试表的列定义
  protected static final String COL_NAME5 = "c5"; // 列名5常量，用于测试表的列定义
  protected static final String COL_NAME6 = "c6"; // 列名6常量，用于测试表的列定义
  protected static final String COL_NAME7 = "c7"; // 列名7常量，用于测试表的列定义
  protected static final String COL_NAME8 = "c8"; // 列名8常量，用于测试表的列定义
  protected static final String COL_NAME9 = "c9"; // 列名9常量，用于测试表的列定义
  protected static final String COL_NAME10 = "c10"; // 列名10常量，用于测试表的列定义
  protected static final String COL_NAME11 = "c11"; // 列名11常量，用于测试表的列定义
  private static final String COL_NAME12 = "c12"; // 列名12常量，用于测试表的列定义
  private static final String COL_NAME13 = "c13"; // 列名13常量，用于测试表的列定义
  private static final String COL_NAME14 = "c14"; // 列名14常量，用于测试表的列定义
  private static final String COL_NAME15 = "c15"; // 列名15常量，用于测试表的列定义

  protected static final TableMetadata TABLE_METADATA =
      TableMetadata.newBuilder()
          .addColumn(COL_NAME1, DataType.INT)
          .addColumn(COL_NAME2, DataType.TEXT)
          .addColumn(COL_NAME3, DataType.TEXT)
          .addColumn(COL_NAME4, DataType.INT)
          .addColumn(COL_NAME5, DataType.INT)
          .addColumn(COL_NAME6, DataType.TEXT)
          .addColumn(COL_NAME7, DataType.BIGINT)
          .addColumn(COL_NAME8, DataType.FLOAT)
          .addColumn(COL_NAME9, DataType.DOUBLE)
          .addColumn(COL_NAME10, DataType.BOOLEAN)
          .addColumn(COL_NAME11, DataType.BLOB)
          .addColumn(COL_NAME12, DataType.DATE)
          .addColumn(COL_NAME13, DataType.TIME)
          .addColumn(COL_NAME14, DataType.TIMESTAMPTZ)
          .addPartitionKey(COL_NAME2)
          .addPartitionKey(COL_NAME1)
          .addClusteringKey(COL_NAME4, Scan.Ordering.Order.ASC)
          .addClusteringKey(COL_NAME3, Scan.Ordering.Order.DESC)
          .addSecondaryIndex(COL_NAME5)
          .addSecondaryIndex(COL_NAME6)
          .build(); // 标准测试表的元数据定义，包含多种数据类型、复合分区键、复合聚簇键和二级索引
  protected TransactionFactory transactionFactory; // 事务工厂实例，用于创建事务管理器和管理员对象
  protected DistributedTransactionAdmin admin; // 分布式事务管理员实例，用于执行命名空间和表的DDL操作
  protected String namespace1; // 第一个测试命名空间名称
  protected String namespace2; // 第二个测试命名空间名称
  protected String namespace3; // 第三个测试命名空间名称，用于临时测试场景
  protected String systemNamespaceName; // 系统命名空间名称，用于存储ScalarDB的元数据

  @BeforeAll
  public void beforeAll() throws Exception { // 在所有测试方法执行前初始化测试环境，包括创建事务工厂、管理员对象和测试表
    String testName = getTestName(); // 获取当前测试的名称，用于生成唯一的命名空间
    initialize(testName); // 初始化测试环境，由子类实现特定存储后端的初始化逻辑
    Properties properties = getProperties(testName); // 获取测试配置属性，包含连接信息和存储后端配置
    transactionFactory = TransactionFactory.create(properties); // 根据配置属性创建事务工厂
    admin = transactionFactory.getTransactionAdmin(); // 从事务工厂获取分布式事务管理员实例
    namespace1 = getNamespaceBaseName() + testName + "1"; // 构建第一个测试命名空间名称
    namespace2 = getNamespaceBaseName() + testName + "2"; // 构建第二个测试命名空间名称
    namespace3 = getNamespaceBaseName() + testName + "3"; // 构建第三个测试命名空间名称
    systemNamespaceName = DatabaseConfig.getSystemNamespaceName(properties); // 从配置中获取系统命名空间名称
    createTables(); // 创建测试所需的命名空间、协调器表和测试表
  }

  protected abstract String getTestName(); // 抽象方法，由子类实现以返回当前测试的名称，用于生成唯一的命名空间

  protected void initialize(String testName) throws Exception {} // 初始化方法，子类可重写以执行特定存储后端的初始化操作

  protected abstract Properties getProperties(String testName); // 抽象方法，由子类实现以返回测试配置属性，包含存储后端的连接信息

  protected TableMetadata getTableMetadata() { // 获取标准测试表的元数据定义
    return TABLE_METADATA; // 返回预定义的表元数据
  }

  protected String getNamespaceBaseName() { // 获取命名空间的基础名称前缀
    return NAMESPACE_BASE_NAME; // 返回预定义的命名空间基础名称
  }

  private void createTables() throws ExecutionException { // 创建测试所需的命名空间、协调器表和测试表
    Map<String, String> options = getCreationOptions(); // 获取创建选项，子类可重写以提供特定存储后端的创建参数
    for (String namespace : Arrays.asList(namespace1, namespace2)) { // 遍历前两个测试命名空间
      admin.createNamespace(namespace, true, options); // 创建命名空间，如果已存在则忽略
      for (String table : Arrays.asList(TABLE1, TABLE2, TABLE3)) { // 遍历三个测试表
        admin.createTable(namespace, table, getTableMetadata(), true, options); // 在命名空间中创建表，如果已存在则忽略
      }
    }
    admin.createCoordinatorTables(true, options); // 创建协调器表，用于管理分布式事务的协调信息
  }

  protected Map<String, String> getCreationOptions() { // 获取创建选项，子类可重写以提供特定存储后端的创建参数
    return Collections.emptyMap(); // 默认返回空的选项映射
  }

  protected abstract AdminTestUtils getAdminTestUtils(String testName); // 抽象方法，由子类实现以返回管理员测试工具实例，用于执行特定存储后端的测试辅助操作

  @AfterAll
  public void afterAll() throws Exception { // 在所有测试方法执行后清理测试环境，包括删除测试表和管理员资源
    try {
      dropTables(); // 删除所有测试表和命名空间
    } catch (Exception e) {
      logger.warn("Failed to drop tables", e); // 记录删除表失败的警告日志
    }

    try {
      if (admin != null) { // 检查管理员实例是否存在
        admin.close(); // 关闭管理员实例，释放相关资源
      }
    } catch (Exception e) {
      logger.warn("Failed to close admin", e); // 记录关闭管理员失败的警告日志
    }
  }

  private void dropTables() throws ExecutionException { // 删除所有测试表和命名空间
    for (String namespace : Arrays.asList(namespace1, namespace2)) { // 遍历前两个测试命名空间
      for (String table : Arrays.asList(TABLE1, TABLE2, TABLE3)) { // 遍历三个测试表
        admin.dropTable(namespace, table); // 删除表
      }
      admin.dropNamespace(namespace); // 删除命名空间
    }
    admin.dropCoordinatorTables(); // 删除协调器表
  }

  @Test
  public void getTableMetadata_CorrectTableGiven_ShouldReturnCorrectMetadata()
      throws ExecutionException { // 测试获取表元数据功能，验证返回的元数据是否与创建时的元数据一致
    // Arrange
    if (isTimestampTypeSupported()) { // 检查存储后端是否支持TIMESTAMP类型
      admin.addNewColumnToTable(namespace1, TABLE1, COL_NAME15, DataType.TIMESTAMP); // 添加TIMESTAMP类型的列以测试元数据获取
    }

    // Act
    TableMetadata tableMetadata = admin.getTableMetadata(namespace1, TABLE1); // 获取指定表的元数据

    // Assert
    assertThat(tableMetadata).isNotNull(); // 断言表元数据不为空

    assertThat(tableMetadata.getPartitionKeyNames().size()).isEqualTo(2); // 断言分区键数量为2
    Iterator<String> iterator = tableMetadata.getPartitionKeyNames().iterator(); // 获取分区键名称迭代器
    assertThat(iterator.next()).isEqualTo(COL_NAME2); // 断言第一个分区键为COL_NAME2
    assertThat(iterator.next()).isEqualTo(COL_NAME1); // 断言第二个分区键为COL_NAME1

    assertThat(tableMetadata.getClusteringKeyNames().size()).isEqualTo(2); // 断言聚簇键数量为2
    iterator = tableMetadata.getClusteringKeyNames().iterator(); // 获取聚簇键名称迭代器
    assertThat(iterator.next()).isEqualTo(COL_NAME4); // 断言第一个聚簇键为COL_NAME4
    assertThat(iterator.next()).isEqualTo(COL_NAME3); // 断言第二个聚簇键为COL_NAME3

    if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
      assertThat(tableMetadata.getColumnNames().size()).isEqualTo(15); // 断言列数量为15（包含TIMESTAMP列）
    } else {
      assertThat(tableMetadata.getColumnNames().size()).isEqualTo(14); // 断言列数量为14（不包含TIMESTAMP列）
    }
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME1)).isTrue(); // 断言包含COL_NAME1列
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME2)).isTrue(); // 断言包含COL_NAME2列
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME3)).isTrue(); // 断言包含COL_NAME3列
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME4)).isTrue(); // 断言包含COL_NAME4列
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME5)).isTrue(); // 断言包含COL_NAME5列
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME6)).isTrue(); // 断言包含COL_NAME6列
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME7)).isTrue(); // 断言包含COL_NAME7列
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME8)).isTrue(); // 断言包含COL_NAME8列
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME9)).isTrue(); // 断言包含COL_NAME9列
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME10)).isTrue(); // 断言包含COL_NAME10列
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME11)).isTrue(); // 断言包含COL_NAME11列
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME12)).isTrue(); // 断言包含COL_NAME12列
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME13)).isTrue(); // 断言包含COL_NAME13列
    assertThat(tableMetadata.getColumnNames().contains(COL_NAME14)).isTrue(); // 断言包含COL_NAME14列
    if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
      assertThat(tableMetadata.getColumnNames().contains(COL_NAME15)).isTrue(); // 断言包含COL_NAME15列
    }

    assertThat(tableMetadata.getColumnDataType(COL_NAME1)).isEqualTo(DataType.INT); // 断言COL_NAME1的数据类型为INT
    assertThat(tableMetadata.getColumnDataType(COL_NAME2)).isEqualTo(DataType.TEXT); // 断言COL_NAME2的数据类型为TEXT
    assertThat(tableMetadata.getColumnDataType(COL_NAME3)).isEqualTo(DataType.TEXT); // 断言COL_NAME3的数据类型为TEXT
    assertThat(tableMetadata.getColumnDataType(COL_NAME4)).isEqualTo(DataType.INT); // 断言COL_NAME4的数据类型为INT
    assertThat(tableMetadata.getColumnDataType(COL_NAME5)).isEqualTo(DataType.INT); // 断言COL_NAME5的数据类型为INT
    assertThat(tableMetadata.getColumnDataType(COL_NAME6)).isEqualTo(DataType.TEXT); // 断言COL_NAME6的数据类型为TEXT
    assertThat(tableMetadata.getColumnDataType(COL_NAME7)).isEqualTo(DataType.BIGINT); // 断言COL_NAME7的数据类型为BIGINT
    assertThat(tableMetadata.getColumnDataType(COL_NAME8)).isEqualTo(DataType.FLOAT); // 断言COL_NAME8的数据类型为FLOAT
    assertThat(tableMetadata.getColumnDataType(COL_NAME9)).isEqualTo(DataType.DOUBLE); // 断言COL_NAME9的数据类型为DOUBLE
    assertThat(tableMetadata.getColumnDataType(COL_NAME10)).isEqualTo(DataType.BOOLEAN); // 断言COL_NAME10的数据类型为BOOLEAN
    assertThat(tableMetadata.getColumnDataType(COL_NAME11)).isEqualTo(DataType.BLOB); // 断言COL_NAME11的数据类型为BLOB
    assertThat(tableMetadata.getColumnDataType(COL_NAME12)).isEqualTo(DataType.DATE); // 断言COL_NAME12的数据类型为DATE
    assertThat(tableMetadata.getColumnDataType(COL_NAME13)).isEqualTo(DataType.TIME); // 断言COL_NAME13的数据类型为TIME
    assertThat(tableMetadata.getColumnDataType(COL_NAME14)).isEqualTo(DataType.TIMESTAMPTZ); // 断言COL_NAME14的数据类型为TIMESTAMPTZ
    if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
      assertThat(tableMetadata.getColumnDataType(COL_NAME15)).isEqualTo(DataType.TIMESTAMP); // 断言COL_NAME15的数据类型为TIMESTAMP
    }

    assertThat(tableMetadata.getClusteringOrder(COL_NAME1)).isNull(); // 断言COL_NAME1不是聚簇键
    assertThat(tableMetadata.getClusteringOrder(COL_NAME2)).isNull(); // 断言COL_NAME2不是聚簇键
    assertThat(tableMetadata.getClusteringOrder(COL_NAME3)).isEqualTo(Scan.Ordering.Order.DESC); // 断言COL_NAME3的聚簇顺序为降序
    assertThat(tableMetadata.getClusteringOrder(COL_NAME4)).isEqualTo(Scan.Ordering.Order.ASC); // 断言COL_NAME4的聚簇顺序为升序
    assertThat(tableMetadata.getClusteringOrder(COL_NAME5)).isNull(); // 断言COL_NAME5不是聚簇键
    assertThat(tableMetadata.getClusteringOrder(COL_NAME6)).isNull(); // 断言COL_NAME6不是聚簇键
    assertThat(tableMetadata.getClusteringOrder(COL_NAME7)).isNull(); // 断言COL_NAME7不是聚簇键
    assertThat(tableMetadata.getClusteringOrder(COL_NAME8)).isNull(); // 断言COL_NAME8不是聚簇键
    assertThat(tableMetadata.getClusteringOrder(COL_NAME9)).isNull(); // 断言COL_NAME9不是聚簇键
    assertThat(tableMetadata.getClusteringOrder(COL_NAME10)).isNull(); // 断言COL_NAME10不是聚簇键
    assertThat(tableMetadata.getClusteringOrder(COL_NAME11)).isNull(); // 断言COL_NAME11不是聚簇键
    assertThat(tableMetadata.getClusteringOrder(COL_NAME12)).isNull(); // 断言COL_NAME12不是聚簇键
    assertThat(tableMetadata.getClusteringOrder(COL_NAME13)).isNull(); // 断言COL_NAME13不是聚簇键
    assertThat(tableMetadata.getClusteringOrder(COL_NAME14)).isNull(); // 断言COL_NAME14不是聚簇键
    assertThat(tableMetadata.getClusteringOrder(COL_NAME15)).isNull(); // 断言COL_NAME15不是聚簇键

    Set<String> expectedSecondaryIndexNames = getTableMetadata().getSecondaryIndexNames(); // 获取预期的二级索引名称集合
    assertThat(tableMetadata.getSecondaryIndexNames())
        .containsExactlyInAnyOrderElementsOf(expectedSecondaryIndexNames); // 断言二级索引名称集合与预期一致
  }

  @Test
  public void getTableMetadata_WrongTableGiven_ShouldReturnNull() throws ExecutionException { // 测试获取不存在的表元数据功能，验证返回null
    // Arrange

    // Act
    TableMetadata tableMetadata = admin.getTableMetadata("wrong_ns", "wrong_table"); // 获取不存在表的元数据

    // Assert
    assertThat(tableMetadata).isNull(); // 断言返回null
  }

  @Test
  public void createNamespace_ForNonExistingNamespace_ShouldCreateNamespaceProperly()
      throws ExecutionException { // 测试创建不存在的命名空间功能，验证命名空间创建成功
    try {
      // Arrange

      // Act
      admin.createNamespace(namespace3, getCreationOptions()); // 创建命名空间

      // Assert
      assertThat(admin.namespaceExists(namespace3)).isTrue(); // 断言命名空间存在
    } finally {
      admin.dropNamespace(namespace3, true); // 清理测试数据，删除命名空间
    }
  }

  @Test
  public void createNamespace_ForExistingNamespace_ShouldThrowIllegalArgumentException() { // 测试创建已存在的命名空间功能，验证抛出IllegalArgumentException
    // Arrange

    // Act Assert
    assertThatThrownBy(() -> admin.createNamespace(namespace1, getCreationOptions()))
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
  }

  @Test
  public void createNamespace_IfNotExists_ForExistingNamespace_ShouldNotThrowAnyException() { // 测试使用ifNotExists参数创建已存在的命名空间功能，验证不抛出异常
    // Arrange

    // Act Assert
    assertThatCode(() -> admin.createNamespace(namespace1, true, getCreationOptions()))
        .doesNotThrowAnyException(); // 断言不抛出任何异常
  }

  @Test
  public void dropNamespace_ForNonExistingNamespace_ShouldDropNamespaceProperly()
      throws ExecutionException { // 测试删除不存在的命名空间功能，验证命名空间删除成功
    try {
      // Arrange
      admin.createNamespace(namespace3, getCreationOptions()); // 创建命名空间

      // Act
      admin.dropNamespace(namespace3); // 删除命名空间

      // Assert
      assertThat(admin.namespaceExists(namespace3)).isFalse(); // 断言命名空间不存在
    } finally {
      admin.dropNamespace(namespace3, true); // 清理测试数据，删除命名空间
    }
  }

  @Test
  public void dropNamespace_ForNonExistingNamespace_ShouldThrowIllegalArgumentException() { // 测试删除不存在的命名空间功能，验证抛出IllegalArgumentException
    // Arrange

    // Act Assert
    assertThatThrownBy(() -> admin.dropNamespace(namespace3))
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
  }

  @Test
  public void dropNamespace_ForNonEmptyNamespace_ShouldThrowIllegalArgumentException()
      throws ExecutionException { // 测试删除非空命名空间功能，验证抛出IllegalArgumentException
    try {
      // Arrange
      admin.createNamespace(namespace3, getCreationOptions()); // 创建命名空间
      admin.createTable(namespace3, TABLE1, getTableMetadata(), getCreationOptions()); // 在命名空间中创建表

      // Act Assert
      assertThatThrownBy(() -> admin.dropNamespace(namespace3))
          .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
    } finally {
      admin.dropTable(namespace3, TABLE1, true); // 清理测试数据，删除表
      admin.dropNamespace(namespace3, true); // 清理测试数据，删除命名空间
    }
  }

  @Test
  public void dropNamespace_IfExists_ForNonExistingNamespace_ShouldNotThrowAnyException() { // 测试使用ifExists参数删除不存在的命名空间功能，验证不抛出异常
    // Arrange

    // Act Assert
    assertThatCode(() -> admin.dropNamespace(namespace3, true)).doesNotThrowAnyException(); // 断言不抛出任何异常
  }

  @Test
  public void createTable_ForNonExistingTable_ShouldCreateTableProperly()
      throws ExecutionException { // 测试创建不存在的表功能，验证表创建成功
    try {
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取创建选项

      // Act
      admin.createTable(namespace1, TABLE4, getTableMetadata(), options); // 创建表

      // Assert
      assertThat(admin.tableExists(namespace1, TABLE4)).isTrue(); // 断言表存在
    } finally {
      admin.dropTable(namespace1, TABLE4, true); // 清理测试数据，删除表
    }
  }

  @Test
  public void createTable_ForExistingTable_ShouldThrowIllegalArgumentException() { // 测试创建已存在的表功能，验证抛出IllegalArgumentException
    // Arrange

    // Act Assert
    assertThatThrownBy(
            () -> admin.createTable(namespace1, TABLE1, getTableMetadata(), getCreationOptions()))
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
  }

  @Test
  public void createTable_ForNonExistingNamespace_ShouldThrowIllegalArgumentException() { // 测试在不存在的命名空间中创建表功能，验证抛出IllegalArgumentException
    // Arrange

    // Act Assert
    assertThatThrownBy(
            () -> admin.createTable(namespace3, TABLE1, getTableMetadata(), getCreationOptions()))
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
  }

  @Test
  public void createTable_IfNotExists_ForExistingNamespace_ShouldNotThrowAnyException() { // 测试使用ifNotExists参数创建已存在的表功能，验证不抛出异常
    // Arrange

    // Act Assert
    assertThatCode(
            () ->
                admin.createTable(
                    namespace1, TABLE1, getTableMetadata(), true, getCreationOptions()))
        .doesNotThrowAnyException(); // 断言不抛出任何异常
  }

  @Test
  public void dropTable_ForExistingTable_ShouldDropTableProperly() throws ExecutionException { // 测试删除已存在的表功能，验证表删除成功
    try {
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      admin.createTable(namespace1, TABLE4, getTableMetadata(), options); // 创建表

      // Act
      admin.dropTable(namespace1, TABLE4); // 删除表

      // Assert
      assertThat(admin.tableExists(namespace1, TABLE4)).isFalse(); // 断言表不存在
    } finally {
      admin.dropTable(namespace1, TABLE4, true); // 清理测试数据，删除表
    }
  }

  @Test
  public void dropTable_ForNonExistingTable_ShouldThrowIllegalArgumentException() { // 测试删除不存在的表功能，验证抛出IllegalArgumentException
    // Arrange

    // Act Assert
    assertThatThrownBy(() -> admin.dropTable(namespace1, TABLE4))
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
  }

  @Test
  public void dropTable_IfExists_ForNonExistingTable_ShouldNotThrowAnyException() { // 测试使用ifExists参数删除不存在的表功能，验证不抛出异常
    // Arrange

    // Act Assert
    assertThatCode(() -> admin.dropTable(namespace1, TABLE4, true)).doesNotThrowAnyException(); // 断言不抛出任何异常
  }

  @Test
  public void truncateTable_ShouldTruncateProperly()
      throws ExecutionException, TransactionException { // 测试清空表功能，验证表数据被清空
    // Use a separate table name to avoid hitting the stale cache, which can cause test failure when
    // executing DMLs
    String table = "table_for_truncate"; // 使用单独的表名以避免缓存问题

    try {
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      admin.createTable(namespace1, table, getTableMetadata(), true, options); // 创建表
      Key partitionKey = Key.of(COL_NAME2, "aaa", COL_NAME1, 1); // 构建分区键
      Key clusteringKey = Key.of(COL_NAME4, 2, COL_NAME3, "bbb"); // 构建聚簇键
      transactionalInsert( // 插入测试数据
          Insert.newBuilder()
              .namespace(namespace1)
              .table(table)
              .partitionKey(partitionKey)
              .clusteringKey(clusteringKey)
              .intValue(COL_NAME5, 3)
              .textValue(COL_NAME6, "ccc")
              .bigIntValue(COL_NAME7, 4L)
              .floatValue(COL_NAME8, 1.0f)
              .doubleValue(COL_NAME9, 1.0d)
              .booleanValue(COL_NAME10, true)
              .blobValue(COL_NAME11, "ddd".getBytes(StandardCharsets.UTF_8))
              .build());

      // Act
      admin.truncateTable(namespace1, table); // 清空表

      // Assert
      List<Result> results =
          transactionalScan( // 扫描表获取数据
              Scan.newBuilder()
                  .namespace(namespace1)
                  .table(table)
                  .partitionKey(partitionKey)
                  .build());
      assertThat(results).isEmpty(); // 断言结果为空
    } finally {
      admin.dropTable(namespace1, table, true); // 清理测试数据，删除表
    }
  }

  @Test
  public void truncateTable_ForNonExistingTable_ShouldThrowIllegalArgumentException() { // 测试清空不存在的表功能，验证抛出IllegalArgumentException
    // Arrange

    // Act Assert
    assertThatThrownBy(() -> admin.truncateTable(namespace1, TABLE4))
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
  }

  @Test
  public void getNamespaceTableNames_ShouldReturnCorrectTables() throws ExecutionException { // 测试获取命名空间下的表名功能，验证返回的表名列表正确
    // Arrange

    // Act
    Set<String> actual = admin.getNamespaceTableNames(namespace1); // 获取命名空间下的表名

    // Assert
    assertThat(actual).isEqualTo(new HashSet<>(Arrays.asList(TABLE1, TABLE2, TABLE3))); // 断言表名列表与预期一致
  }

  @Test
  public void namespaceExists_ShouldReturnCorrectResults() throws ExecutionException { // 测试检查命名空间是否存在功能，验证返回结果正确
    // Arrange

    // Act Assert
    assertThat(admin.namespaceExists(namespace1)).isTrue(); // 断言namespace1存在
    assertThat(admin.namespaceExists(namespace2)).isTrue(); // 断言namespace2存在
    assertThat(admin.namespaceExists(namespace3)).isFalse(); // 断言namespace3不存在
  }

  @Test
  public void tableExists_ShouldReturnCorrectResults() throws ExecutionException { // 测试检查表是否存在功能，验证返回结果正确
    // Arrange

    // Act Assert
    assertThat(admin.tableExists(namespace1, TABLE1)).isTrue(); // 断言TABLE1存在
    assertThat(admin.tableExists(namespace1, TABLE2)).isTrue(); // 断言TABLE2存在
    assertThat(admin.tableExists(namespace1, TABLE3)).isTrue(); // 断言TABLE3存在
    assertThat(admin.tableExists(namespace1, TABLE4)).isFalse(); // 断言TABLE4不存在
  }

  @Test
  public void createIndex_ForAllDataTypesWithExistingData_ShouldCreateIndexesCorrectly()
      throws Exception { // 测试为所有数据类型的列创建索引功能，验证索引创建成功
    // Use a separate table name to avoid hitting the stale cache, which can cause test failure when
    // executing DMLs
    String table = "table_for_create_index"; // 使用单独的表名以避免缓存问题

    try {
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata.Builder metadataBuilder =
          TableMetadata.newBuilder()
              .addColumn(COL_NAME1, DataType.INT)
              .addColumn(COL_NAME2, DataType.INT)
              .addColumn(COL_NAME3, DataType.TEXT)
              .addColumn(COL_NAME4, DataType.BIGINT)
              .addColumn(COL_NAME5, DataType.FLOAT)
              .addColumn(COL_NAME6, DataType.DOUBLE)
              .addColumn(COL_NAME7, DataType.BOOLEAN)
              .addColumn(COL_NAME8, DataType.BLOB)
              .addColumn(COL_NAME9, DataType.TEXT)
              .addColumn(COL_NAME10, DataType.DATE)
              .addColumn(COL_NAME11, DataType.TIME)
              .addColumn(COL_NAME12, DataType.TIMESTAMPTZ)
              .addPartitionKey(COL_NAME1)
              .addSecondaryIndex(COL_NAME9); // 构建表元数据
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        metadataBuilder = metadataBuilder.addColumn(COL_NAME13, DataType.TIMESTAMP); // 添加TIMESTAMP列
      }
      TableMetadata metadata = metadataBuilder.build(); // 构建表元数据
      admin.createTable(namespace1, table, metadata, options); // 创建表
      InsertBuilder.Buildable insert =
          Insert.newBuilder()
              .namespace(namespace1)
              .table(table)
              .partitionKey(Key.ofInt(COL_NAME1, 1))
              .intValue(COL_NAME2, 2)
              .textValue(COL_NAME3, "3")
              .bigIntValue(COL_NAME4, 4)
              .floatValue(COL_NAME5, 5)
              .doubleValue(COL_NAME6, 6)
              .booleanValue(COL_NAME7, true)
              .blobValue(COL_NAME8, "8".getBytes(StandardCharsets.UTF_8))
              .textValue(COL_NAME9, "9")
              .dateValue(COL_NAME10, LocalDate.of(2020, 6, 2))
              .timeValue(COL_NAME11, LocalTime.of(12, 2, 6, 123_456_000))
              .timestampTZValue(
                  COL_NAME12,
                  LocalDateTime.of(LocalDate.of(2020, 6, 2), LocalTime.of(12, 2, 6, 123_000_000))
                      .toInstant(ZoneOffset.UTC)); // 构建插入语句
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        insert.timestampValue(
            COL_NAME13,
            LocalDateTime.of(LocalDate.of(2020, 6, 2), LocalTime.of(12, 2, 6, 123_000_000))); // 添加TIMESTAMP值
      }
      transactionalInsert(insert.build()); // 插入数据

      // Act
      admin.createIndex(namespace1, table, COL_NAME2, options); // 为COL_NAME2创建索引
      if (isCreateIndexOnTextColumnEnabled()) { // 检查是否支持为TEXT列创建索引
        admin.createIndex(namespace1, table, COL_NAME3, options); // 为COL_NAME3创建索引
      }
      admin.createIndex(namespace1, table, COL_NAME4, options); // 为COL_NAME4创建索引
      admin.createIndex(namespace1, table, COL_NAME5, options); // 为COL_NAME5创建索引
      admin.createIndex(namespace1, table, COL_NAME6, options); // 为COL_NAME6创建索引
      if (isIndexOnBooleanColumnSupported()) { // 检查是否支持为BOOLEAN列创建索引
        admin.createIndex(namespace1, table, COL_NAME7, options); // 为COL_NAME7创建索引
      }
      if (isIndexOnBlobColumnSupported()) { // 检查是否支持为BLOB列创建索引
        admin.createIndex(namespace1, table, COL_NAME8, options); // 为COL_NAME8创建索引
      }
      admin.createIndex(namespace1, table, COL_NAME10, options); // 为COL_NAME10创建索引
      admin.createIndex(namespace1, table, COL_NAME11, options); // 为COL_NAME11创建索引
      admin.createIndex(namespace1, table, COL_NAME12, options); // 为COL_NAME12创建索引
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        admin.createIndex(namespace1, table, COL_NAME13, options); // 为COL_NAME13创建索引
      }

      // Assert
      assertThat(admin.indexExists(namespace1, table, COL_NAME2)).isTrue(); // 断言COL_NAME2索引存在
      if (isCreateIndexOnTextColumnEnabled()) { // 检查是否支持为TEXT列创建索引
        assertThat(admin.indexExists(namespace1, table, COL_NAME3)).isTrue(); // 断言COL_NAME3索引存在
      }
      assertThat(admin.indexExists(namespace1, table, COL_NAME4)).isTrue(); // 断言COL_NAME4索引存在
      assertThat(admin.indexExists(namespace1, table, COL_NAME5)).isTrue(); // 断言COL_NAME5索引存在
      assertThat(admin.indexExists(namespace1, table, COL_NAME6)).isTrue(); // 断言COL_NAME6索引存在
      if (isIndexOnBooleanColumnSupported()) { // 检查是否支持为BOOLEAN列创建索引
        assertThat(admin.indexExists(namespace1, table, COL_NAME7)).isTrue(); // 断言COL_NAME7索引存在
      }
      if (isIndexOnBlobColumnSupported()) { // 检查是否支持为BLOB列创建索引
        assertThat(admin.indexExists(namespace1, table, COL_NAME8)).isTrue(); // 断言COL_NAME8索引存在
      }
      assertThat(admin.indexExists(namespace1, table, COL_NAME9)).isTrue(); // 断言COL_NAME9索引存在
      assertThat(admin.indexExists(namespace1, table, COL_NAME10)).isTrue(); // 断言COL_NAME10索引存在
      assertThat(admin.indexExists(namespace1, table, COL_NAME11)).isTrue(); // 断言COL_NAME11索引存在
      assertThat(admin.indexExists(namespace1, table, COL_NAME12)).isTrue(); // 断言COL_NAME12索引存在
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        assertThat(admin.indexExists(namespace1, table, COL_NAME13)).isTrue(); // 断言COL_NAME13索引存在
      }

      Set<String> actualSecondaryIndexNames =
          admin.getTableMetadata(namespace1, table).getSecondaryIndexNames(); // 获取实际的二级索引名称集合
      assertThat(actualSecondaryIndexNames)
          .contains(COL_NAME2, COL_NAME4, COL_NAME5, COL_NAME9, COL_NAME10, COL_NAME11, COL_NAME12); // 断言包含预期的索引名称
      int indexCount = 8; // 初始化索引计数
      if (isIndexOnBooleanColumnSupported()) { // 检查是否支持为BOOLEAN列创建索引
        assertThat(actualSecondaryIndexNames).contains(COL_NAME7); // 断言包含COL_NAME7
        indexCount++; // 增加索引计数
      }
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        assertThat(actualSecondaryIndexNames).contains(COL_NAME13); // 断言包含COL_NAME13
        indexCount++; // 增加索引计数
      }
      if (isCreateIndexOnTextColumnEnabled()) { // 检查是否支持为TEXT列创建索引
        assertThat(actualSecondaryIndexNames).contains(COL_NAME3); // 断言包含COL_NAME3
        indexCount += 1; // 增加索引计数
      }
      if (isIndexOnBlobColumnSupported()) { // 检查是否支持为BLOB列创建索引
        assertThat(actualSecondaryIndexNames).contains(COL_NAME8); // 断言包含COL_NAME8
        indexCount += 1; // 增加索引计数
      }
      assertThat(actualSecondaryIndexNames).hasSize(indexCount); // 断言索引数量正确
    } finally {
      admin.dropTable(namespace1, table, true); // 清理测试数据，删除表
    }
  }

  @Test
  public void createIndex_ForNonExistingTable_ShouldThrowIllegalArgumentException() { // 测试为不存在的表创建索引功能，验证抛出IllegalArgumentException
    // Arrange

    // Act Assert
    assertThatThrownBy(() -> admin.createIndex(namespace1, TABLE4, COL_NAME2, getCreationOptions()))
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
  }

  @Test
  public void createIndex_ForNonExistingColumn_ShouldThrowIllegalArgumentException() { // 测试为不存在的列创建索引功能，验证抛出IllegalArgumentException
    // Arrange

    // Act Assert
    assertThatThrownBy(
            () ->
                admin.createIndex(namespace1, TABLE1, "non-existing_column", getCreationOptions()))
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
  }

  @Test
  public void createIndex_ForAlreadyExistingIndex_ShouldThrowIllegalArgumentException()
      throws ExecutionException { // 测试为已存在索引的列创建索引功能，验证抛出IllegalArgumentException
    try {
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata metadata =
          TableMetadata.newBuilder()
              .addColumn(COL_NAME1, DataType.INT)
              .addColumn(COL_NAME2, DataType.INT)
              .addPartitionKey(COL_NAME1)
              .addSecondaryIndex(COL_NAME2)
              .build(); // 构建带索引的表元数据
      admin.createTable(namespace1, TABLE4, metadata, options); // 创建表

      // Act Assert
      assertThatThrownBy(
              () -> admin.createIndex(namespace1, TABLE4, COL_NAME2, getCreationOptions()))
          .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
    } finally {
      admin.dropTable(namespace1, TABLE4, true); // 清理测试数据，删除表
    }
  }

  @Test
  public void createIndex_IfNotExists_ForAlreadyExistingIndex_ShouldNotThrowAnyException()
      throws ExecutionException { // 测试使用ifNotExists参数为已存在索引的列创建索引功能，验证不抛出异常
    try {
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata metadata =
          TableMetadata.newBuilder()
              .addColumn(COL_NAME1, DataType.INT)
              .addColumn(COL_NAME2, DataType.INT)
              .addPartitionKey(COL_NAME1)
              .addSecondaryIndex(COL_NAME2)
              .build(); // 构建带索引的表元数据
      admin.createTable(namespace1, TABLE4, metadata, options); // 创建表

      // Act Assert
      assertThatCode(
              () -> admin.createIndex(namespace1, TABLE4, COL_NAME2, true, getCreationOptions()))
          .doesNotThrowAnyException(); // 断言不抛出任何异常
    } finally {
      admin.dropTable(namespace1, TABLE4, true); // 清理测试数据，删除表
    }
  }

  @Test
  public void dropIndex_ForAllDataTypesWithExistingData_ShouldDropIndexCorrectly()
      throws Exception { // 测试删除所有数据类型列的索引功能，验证索引删除成功
    // Use a separate table name to avoid hitting the stale cache, which can cause test failure when
    // executing DMLs
    String table = "table_for_drop_index"; // 使用单独的表名以避免缓存问题

    try {
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata.Builder metadataBuilder =
          TableMetadata.newBuilder()
              .addColumn(COL_NAME1, DataType.INT)
              .addColumn(COL_NAME2, DataType.INT)
              .addColumn(COL_NAME3, DataType.TEXT)
              .addColumn(COL_NAME4, DataType.BIGINT)
              .addColumn(COL_NAME5, DataType.FLOAT)
              .addColumn(COL_NAME6, DataType.DOUBLE)
              .addColumn(COL_NAME7, DataType.BOOLEAN)
              .addColumn(COL_NAME8, DataType.BLOB)
              .addColumn(COL_NAME9, DataType.TEXT)
              .addColumn(COL_NAME10, DataType.DATE)
              .addColumn(COL_NAME11, DataType.TIME)
              .addColumn(COL_NAME12, DataType.TIMESTAMPTZ)
              .addPartitionKey(COL_NAME1)
              .addSecondaryIndex(COL_NAME2)
              .addSecondaryIndex(COL_NAME3)
              .addSecondaryIndex(COL_NAME4)
              .addSecondaryIndex(COL_NAME5)
              .addSecondaryIndex(COL_NAME6)
              .addSecondaryIndex(COL_NAME9)
              .addSecondaryIndex(COL_NAME9)
              .addSecondaryIndex(COL_NAME10)
              .addSecondaryIndex(COL_NAME11)
              .addSecondaryIndex(COL_NAME12); // 构建带多个索引的表元数据
      if (isIndexOnBooleanColumnSupported()) { // 检查是否支持为BOOLEAN列创建索引
        metadataBuilder = metadataBuilder.addSecondaryIndex(COL_NAME7); // 添加BOOLEAN列索引
      }
      if (isIndexOnBlobColumnSupported()) { // 检查是否支持为BLOB列创建索引
        metadataBuilder = metadataBuilder.addSecondaryIndex(COL_NAME8); // 添加BLOB列索引
      }
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        metadataBuilder.addColumn(COL_NAME13, DataType.TIMESTAMP); // 添加TIMESTAMP列
        metadataBuilder.addSecondaryIndex(COL_NAME13); // 添加TIMESTAMP列索引
      }
      admin.createTable(namespace1, table, metadataBuilder.build(), options); // 创建表

      InsertBuilder.Buildable insert =
          Insert.newBuilder()
              .namespace(namespace1)
              .table(table)
              .partitionKey(Key.ofInt(COL_NAME1, 1))
              .intValue(COL_NAME2, 2)
              .textValue(COL_NAME3, "3")
              .bigIntValue(COL_NAME4, 4)
              .floatValue(COL_NAME5, 5)
              .doubleValue(COL_NAME6, 6)
              .booleanValue(COL_NAME7, true)
              .blobValue(COL_NAME8, "8".getBytes(StandardCharsets.UTF_8))
              .textValue(COL_NAME9, "9")
              .timeValue(COL_NAME11, LocalTime.of(12, 2, 6, 123_456_000))
              .timestampTZValue(
                  COL_NAME12,
                  LocalDateTime.of(LocalDate.of(2020, 6, 2), LocalTime.of(12, 2, 6, 123_000_000))
                      .toInstant(ZoneOffset.UTC)); // 构建插入语句
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        insert.timestampValue(
            COL_NAME13,
            LocalDateTime.of(LocalDate.of(2020, 6, 2), LocalTime.of(12, 2, 6, 123_000_000))); // 添加TIMESTAMP值
      }
      transactionalInsert(insert.build()); // 插入数据

      // Act
      admin.dropIndex(namespace1, table, COL_NAME2); // 删除COL_NAME2索引
      admin.dropIndex(namespace1, table, COL_NAME3); // 删除COL_NAME3索引
      admin.dropIndex(namespace1, table, COL_NAME4); // 删除COL_NAME4索引
      admin.dropIndex(namespace1, table, COL_NAME5); // 删除COL_NAME5索引
      admin.dropIndex(namespace1, table, COL_NAME6); // 删除COL_NAME6索引
      if (isIndexOnBooleanColumnSupported()) { // 检查是否支持为BOOLEAN列创建索引
        admin.dropIndex(namespace1, table, COL_NAME7); // 删除COL_NAME7索引
      }
      if (isIndexOnBlobColumnSupported()) { // 检查是否支持为BLOB列创建索引
        admin.dropIndex(namespace1, table, COL_NAME8); // 删除COL_NAME8索引
      }
      admin.dropIndex(namespace1, table, COL_NAME10); // 删除COL_NAME10索引
      admin.dropIndex(namespace1, table, COL_NAME11); // 删除COL_NAME11索引
      admin.dropIndex(namespace1, table, COL_NAME12); // 删除COL_NAME12索引
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        admin.dropIndex(namespace1, table, COL_NAME13); // 删除COL_NAME13索引
      }

      // Assert
      assertThat(admin.indexExists(namespace1, table, COL_NAME2)).isFalse(); // 断言COL_NAME2索引不存在
      assertThat(admin.indexExists(namespace1, table, COL_NAME3)).isFalse(); // 断言COL_NAME3索引不存在
      assertThat(admin.indexExists(namespace1, table, COL_NAME4)).isFalse(); // 断言COL_NAME4索引不存在
      assertThat(admin.indexExists(namespace1, table, COL_NAME5)).isFalse(); // 断言COL_NAME5索引不存在
      assertThat(admin.indexExists(namespace1, table, COL_NAME6)).isFalse(); // 断言COL_NAME6索引不存在
      assertThat(admin.indexExists(namespace1, table, COL_NAME7)).isFalse(); // 断言COL_NAME7索引不存在
      assertThat(admin.indexExists(namespace1, table, COL_NAME8)).isFalse(); // 断言COL_NAME8索引不存在
      assertThat(admin.getTableMetadata(namespace1, table).getSecondaryIndexNames())
          .containsOnly(COL_NAME9); // 断言只剩下COL_NAME9索引
      assertThat(admin.indexExists(namespace1, table, COL_NAME10)).isFalse(); // 断言COL_NAME10索引不存在
      assertThat(admin.indexExists(namespace1, table, COL_NAME11)).isFalse(); // 断言COL_NAME11索引不存在
      assertThat(admin.indexExists(namespace1, table, COL_NAME12)).isFalse(); // 断言COL_NAME12索引不存在
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        assertThat(admin.indexExists(namespace1, table, COL_NAME13)).isFalse(); // 断言COL_NAME13索引不存在
      }
    } finally {
      admin.dropTable(namespace1, table, true); // 清理测试数据，删除表
    }
  }

  @Test
  public void dropIndex_ForNonExistingTable_ShouldThrowIllegalArgumentException() { // 测试删除不存在的表的索引功能，验证抛出IllegalArgumentException
    // Arrange

    // Act Assert
    assertThatThrownBy(() -> admin.dropIndex(namespace1, "non-existing-table", COL_NAME2))
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
  }

  @Test
  public void dropIndex_ForNonExistingIndex_ShouldThrowIllegalArgumentException() { // 测试删除不存在的索引功能，验证抛出IllegalArgumentException
    // Arrange

    // Act Assert
    assertThatThrownBy(() -> admin.dropIndex(namespace1, TABLE1, COL_NAME2))
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
  }

  @Test
  public void dropIndex_IfExists_ForNonExistingIndex_ShouldNotThrowAnyException() { // 测试使用ifExists参数删除不存在的索引功能，验证不抛出异常
    // Arrange

    // Act Assert
    assertThatCode(() -> admin.dropIndex(namespace1, TABLE1, COL_NAME2, true))
        .doesNotThrowAnyException(); // 断言不抛出任何异常
  }

  @Test
  public void addNewColumnToTable_AddColumnForEachExistingDataType_ShouldAddNewColumnsCorrectly()
      throws ExecutionException { // 测试为表添加所有现有数据类型的新列功能，验证列添加成功
    try {
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata currentTableMetadata =
          TableMetadata.newBuilder()
              .addPartitionKey("pk1")
              .addColumn("pk1", DataType.TEXT)
              .addColumn("c1", DataType.TEXT)
              .build(); // 构建基础表元数据
      admin.createTable(namespace1, TABLE4, currentTableMetadata, options); // 创建表

      // Act
      admin.addNewColumnToTable(namespace1, TABLE4, "c2", DataType.TEXT); // 添加TEXT列
      admin.addNewColumnToTable(namespace1, TABLE4, "c3", DataType.DOUBLE); // 添加DOUBLE列
      admin.addNewColumnToTable(namespace1, TABLE4, "c4", DataType.INT); // 添加INT列
      admin.addNewColumnToTable(namespace1, TABLE4, "c5", DataType.BIGINT); // 添加BIGINT列
      admin.addNewColumnToTable(namespace1, TABLE4, "c6", DataType.BLOB); // 添加BLOB列
      admin.addNewColumnToTable(namespace1, TABLE4, "c7", DataType.BOOLEAN); // 添加BOOLEAN列
      admin.addNewColumnToTable(namespace1, TABLE4, "c8", DataType.FLOAT); // 添加FLOAT列

      // Assert
      TableMetadata expectedTableMetadata =
          TableMetadata.newBuilder(currentTableMetadata)
              .addColumn("c2", DataType.TEXT)
              .addColumn("c3", DataType.DOUBLE)
              .addColumn("c4", DataType.INT)
              .addColumn("c5", DataType.BIGINT)
              .addColumn("c6", DataType.BLOB)
              .addColumn("c7", DataType.BOOLEAN)
              .addColumn("c8", DataType.FLOAT)
              .build(); // 构建预期的表元数据
      assertThat(admin.getTableMetadata(namespace1, TABLE4)).isEqualTo(expectedTableMetadata); // 断言表元数据与预期一致
    } finally {
      admin.dropTable(namespace1, TABLE4, true); // 清理测试数据，删除表
    }
  }

  @Test
  public void addNewColumnToTable_ForNonExistingTable_ShouldThrowIllegalArgumentException() { // 测试为不存在的表添加列功能，验证抛出IllegalArgumentException
    // Arrange

    // Act Assert
    assertThatThrownBy(
            () -> admin.addNewColumnToTable(namespace1, TABLE4, COL_NAME2, DataType.TEXT))
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
  }

  @Test
  public void addNewColumnToTable_ForAlreadyExistingColumn_ShouldThrowIllegalArgumentException() { // 测试为表添加已存在的列功能，验证抛出IllegalArgumentException
    // Arrange

    // Act Assert
    assertThatThrownBy(
            () -> admin.addNewColumnToTable(namespace1, TABLE1, COL_NAME2, DataType.TEXT))
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
  }

  @Test
  public void
      addNewColumnToTable_IfNotExists_ForAlreadyExistingColumn_ShouldNotThrowAnyException() { // 测试使用ifNotExists参数为表添加已存在的列功能，验证不抛出异常
    // Arrange

    // Act Assert
    assertThatCode(
            () ->
                admin.addNewColumnToTable(
                    namespace1, TABLE1, COL_NAME7, DataType.TEXT, false, true))
        .doesNotThrowAnyException(); // 断言不抛出任何异常
  }

  @Test
  public void dropColumnFromTable_DropColumnForEachExistingDataType_ShouldDropColumnsCorrectly()
      throws ExecutionException { // 测试删除表的所有现有数据类型列功能，验证列删除成功
    try {
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata.Builder currentTableMetadataBuilder =
          TableMetadata.newBuilder()
              .addColumn("c1", DataType.INT)
              .addColumn("c2", DataType.INT)
              .addColumn("c3", DataType.INT)
              .addColumn("c4", DataType.BIGINT)
              .addColumn("c5", DataType.FLOAT)
              .addColumn("c6", DataType.DOUBLE)
              .addColumn("c7", DataType.TEXT)
              .addColumn("c8", DataType.BLOB)
              .addColumn("c9", DataType.DATE)
              .addColumn("c10", DataType.TIME)
              .addColumn("c11", DataType.TIMESTAMPTZ)
              .addPartitionKey("c1")
              .addClusteringKey("c2", Scan.Ordering.Order.ASC); // 构建表元数据
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        currentTableMetadataBuilder.addColumn("c12", DataType.TIMESTAMP); // 添加TIMESTAMP列
      }
      TableMetadata currentTableMetadata = currentTableMetadataBuilder.build(); // 构建表元数据
      admin.createTable(namespace1, TABLE4, currentTableMetadata, options); // 创建表

      // Act
      admin.dropColumnFromTable(namespace1, TABLE4, "c3"); // 删除c3列
      admin.dropColumnFromTable(namespace1, TABLE4, "c4"); // 删除c4列
      admin.dropColumnFromTable(namespace1, TABLE4, "c5"); // 删除c5列
      admin.dropColumnFromTable(namespace1, TABLE4, "c6"); // 删除c6列
      admin.dropColumnFromTable(namespace1, TABLE4, "c7"); // 删除c7列
      admin.dropColumnFromTable(namespace1, TABLE4, "c8"); // 删除c8列
      admin.dropColumnFromTable(namespace1, TABLE4, "c9"); // 删除c9列
      admin.dropColumnFromTable(namespace1, TABLE4, "c10"); // 删除c10列
      admin.dropColumnFromTable(namespace1, TABLE4, "c11"); // 删除c11列
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        admin.dropColumnFromTable(namespace1, TABLE4, "c12"); // 删除c12列
      }

      // Assert
      TableMetadata.Builder expectedTableMetadataBuilder =
          TableMetadata.newBuilder(currentTableMetadata)
              .removeColumn("c3")
              .removeColumn("c4")
              .removeColumn("c5")
              .removeColumn("c6")
              .removeColumn("c7")
              .removeColumn("c8")
              .removeColumn("c9")
              .removeColumn("c10")
              .removeColumn("c11")
              .removeColumn("c12"); // 构建预期的表元数据
      TableMetadata expectedTableMetadata = expectedTableMetadataBuilder.build(); // 构建预期的表元数据
      assertThat(admin.getTableMetadata(namespace1, TABLE4)).isEqualTo(expectedTableMetadata); // 断言表元数据与预期一致
    } finally {
      admin.dropTable(namespace1, TABLE4, true); // 清理测试数据，删除表
    }
  }

  @Test
  public void dropColumnFromTable_ForNonExistingTable_ShouldThrowIllegalArgumentException() { // 测试从不存在的表删除列功能，验证抛出IllegalArgumentException
    // Arrange

    // Act Assert
    assertThatThrownBy(() -> admin.dropColumnFromTable(namespace1, TABLE4, COL_NAME2))
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
  }

  @Test
  public void dropColumnFromTable_ForNonExistingColumn_ShouldThrowIllegalArgumentException() { // 测试从表删除不存在的列功能，验证抛出IllegalArgumentException
    // Arrange

    // Act Assert
    assertThatThrownBy(() -> admin.dropColumnFromTable(namespace1, TABLE1, "nonExistingColumn"))
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
  }

  @Test
  public void dropColumnFromTable_ForPrimaryKeyColumn_ShouldThrowIllegalArgumentException() { // 测试删除主键列功能，验证抛出IllegalArgumentException
    // Arrange

    // Act Assert
    assertThatThrownBy(() -> admin.dropColumnFromTable(namespace1, TABLE1, "c1"))
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
    assertThatThrownBy(() -> admin.dropColumnFromTable(namespace1, TABLE1, "c3"))
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
  }

  @Test
  public void dropColumnFromTable_ForIndexedColumn_ShouldDropColumnAndIndexCorrectly()
      throws ExecutionException { // 测试删除带索引的列功能，验证列和索引都被删除
    try {
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata currentTableMetadata =
          TableMetadata.newBuilder()
              .addColumn("c1", DataType.INT)
              .addColumn("c2", DataType.INT)
              .addColumn("c3", DataType.TEXT)
              .addPartitionKey("c1")
              .addSecondaryIndex("c2")
              .build(); // 构建带索引的表元数据
      admin.createTable(namespace1, TABLE4, currentTableMetadata, options); // 创建表

      // Act
      admin.dropColumnFromTable(namespace1, TABLE4, "c2"); // 删除c2列

      // Assert
      TableMetadata expectedTableMetadata =
          TableMetadata.newBuilder()
              .addColumn("c1", DataType.INT)
              .addColumn("c3", DataType.TEXT)
              .addPartitionKey("c1")
              .build(); // 构建预期的表元数据
      assertThat(admin.getTableMetadata(namespace1, TABLE4)).isEqualTo(expectedTableMetadata); // 断言表元数据与预期一致
      assertThat(admin.indexExists(namespace1, TABLE4, "c2")).isFalse(); // 断言c2索引不存在
    } finally {
      admin.dropTable(namespace1, TABLE4, true); // 清理测试数据，删除表
    }
  }

  @Test
  public void dropColumnFromTable_IfNotExists_ForNonExistingColumn_ShouldNotThrowAnyException() { // 测试使用ifNotExists参数删除不存在的列功能，验证不抛出异常
    // Arrange

    // Act Assert
    assertThatCode(() -> admin.dropColumnFromTable(namespace1, TABLE1, "nonExistingColumn", true))
        .doesNotThrowAnyException(); // 断言不抛出任何异常
  }

  @Test
  public void renameColumn_ShouldRenameColumnCorrectly() throws ExecutionException { // 测试重命名列功能，验证列重命名成功
    try {
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata currentTableMetadata =
          TableMetadata.newBuilder()
              .addColumn("c1", DataType.INT)
              .addColumn("c2", DataType.INT)
              .addPartitionKey("c1")
              .build(); // 构建表元数据
      admin.createTable(namespace1, TABLE4, currentTableMetadata, options); // 创建表

      // Act
      admin.renameColumn(namespace1, TABLE4, "c2", "c3"); // 重命名c2列为c3

      // Assert
      TableMetadata expectedTableMetadata =
          TableMetadata.newBuilder()
              .addColumn("c1", DataType.INT)
              .addColumn("c3", DataType.INT)
              .addPartitionKey("c1")
              .build(); // 构建预期的表元数据
      assertThat(admin.getTableMetadata(namespace1, TABLE4)).isEqualTo(expectedTableMetadata); // 断言表元数据与预期一致
    } finally {
      admin.dropTable(namespace1, TABLE4, true); // 清理测试数据，删除表
    }
  }

  @Test
  public void renameColumn_ForNonExistingTable_ShouldThrowIllegalArgumentException() { // 测试重命名不存在的表的列功能，验证抛出IllegalArgumentException
    // Arrange

    // Act Assert
    assertThatThrownBy(() -> admin.renameColumn(namespace1, TABLE4, "c2", "c3"))
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
  }

  @Test
  public void renameColumn_ForNonExistingColumn_ShouldThrowIllegalArgumentException() { // 测试重命名不存在的列功能，验证抛出IllegalArgumentException
    // Arrange

    // Act Assert
    assertThatThrownBy(() -> admin.renameColumn(namespace1, TABLE1, "nonExistingColumn", "c3"))
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
  }

  @Test
  public void renameColumn_ForPrimaryKeyColumn_ShouldRenameColumnCorrectly()
      throws ExecutionException { // 测试重命名主键列功能，验证主键列重命名成功
    try {
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata currentTableMetadata =
          TableMetadata.newBuilder()
              .addColumn("c1", DataType.INT)
              .addColumn("c2", DataType.INT)
              .addColumn("c3", DataType.TEXT)
              .addColumn("c4", DataType.INT)
              .addColumn("c5", DataType.INT)
              .addPartitionKey("c1")
              .addPartitionKey("c2")
              .addClusteringKey("c3")
              .addClusteringKey("c4")
              .build(); // 构建带复合主键的表元数据
      admin.createTable(namespace1, TABLE4, currentTableMetadata, options); // 创建表

      // Act
      admin.renameColumn(namespace1, TABLE4, "c1", "c6"); // 重命名c1列为c6
      admin.renameColumn(namespace1, TABLE4, "c3", "c7"); // 重命名c3列为c7

      // Assert
      TableMetadata expectedTableMetadata =
          TableMetadata.newBuilder()
              .addColumn("c6", DataType.INT)
              .addColumn("c2", DataType.INT)
              .addColumn("c7", DataType.TEXT)
              .addColumn("c4", DataType.INT)
              .addColumn("c5", DataType.INT)
              .addPartitionKey("c6")
              .addPartitionKey("c2")
              .addClusteringKey("c7")
              .addClusteringKey("c4")
              .build(); // 构建预期的表元数据
      assertThat(admin.getTableMetadata(namespace1, TABLE4)).isEqualTo(expectedTableMetadata); // 断言表元数据与预期一致
    } finally {
      admin.dropTable(namespace1, TABLE4, true); // 清理测试数据，删除表
    }
  }

  @Test
  public void renameColumn_ForIndexKeyColumn_ShouldRenameColumnAndIndexCorrectly()
      throws ExecutionException { // 测试重命名索引列功能，验证列和索引都被重命名
    try {
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata currentTableMetadata =
          TableMetadata.newBuilder()
              .addColumn("c1", DataType.INT)
              .addColumn("c2", DataType.INT)
              .addColumn("c3", DataType.TEXT)
              .addPartitionKey("c1")
              .addClusteringKey("c2")
              .addSecondaryIndex("c3")
              .build(); // 构建带索引的表元数据
      admin.createTable(namespace1, TABLE4, currentTableMetadata, options); // 创建表

      // Act
      admin.renameColumn(namespace1, TABLE4, "c3", "c4"); // 重命名c3列为c4

      // Assert
      TableMetadata expectedTableMetadata =
          TableMetadata.newBuilder()
              .addColumn("c1", DataType.INT)
              .addColumn("c2", DataType.INT)
              .addColumn("c4", DataType.TEXT)
              .addPartitionKey("c1")
              .addClusteringKey("c2")
              .addSecondaryIndex("c4")
              .build(); // 构建预期的表元数据
      assertThat(admin.getTableMetadata(namespace1, TABLE4)).isEqualTo(expectedTableMetadata); // 断言表元数据与预期一致
      assertThat(admin.indexExists(namespace1, TABLE4, "c3")).isFalse(); // 断言c3索引不存在
      assertThat(admin.indexExists(namespace1, TABLE4, "c4")).isTrue(); // 断言c4索引存在
    } finally {
      admin.dropTable(namespace1, TABLE4, true); // 清理测试数据，删除表
    }
  }

  @Test
  public void
      alterColumnType_AlterColumnTypeFromEachExistingDataTypeToText_ShouldAlterColumnTypesCorrectly()
          throws ExecutionException, IOException, TransactionException { // 测试将所有现有数据类型的列转换为TEXT类型功能，验证列类型转换成功
    // Use a separate table name to avoid hitting the stale cache, which can cause test failure when
    // executing DMLs
    String table = "table_for_alter_1"; // 使用单独的表名以避免缓存问题

    try {
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata.Builder currentTableMetadataBuilder =
          TableMetadata.newBuilder()
              .addColumn("c1", DataType.INT)
              .addColumn("c2", DataType.INT)
              .addColumn("c3", DataType.INT)
              .addColumn("c4", DataType.BIGINT)
              .addColumn("c5", DataType.FLOAT)
              .addColumn("c6", DataType.DOUBLE)
              .addColumn("c7", DataType.TEXT)
              .addColumn("c8", DataType.BLOB)
              .addColumn("c9", DataType.DATE)
              .addColumn("c10", DataType.TIME)
              .addColumn("c11", DataType.TIMESTAMPTZ)
              .addPartitionKey("c1")
              .addClusteringKey("c2", Scan.Ordering.Order.ASC); // 构建表元数据
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        currentTableMetadataBuilder.addColumn("c12", DataType.TIMESTAMP); // 添加TIMESTAMP列
      }
      TableMetadata currentTableMetadata = currentTableMetadataBuilder.build(); // 构建表元数据
      admin.createTable(namespace1, table, currentTableMetadata, options); // 创建表
      InsertBuilder.Buildable insert =
          Insert.newBuilder()
              .namespace(namespace1)
              .table(table)
              .partitionKey(Key.ofInt("c1", 1))
              .clusteringKey(Key.ofInt("c2", 2))
              .intValue("c3", 1)
              .bigIntValue("c4", 2L)
              .floatValue("c5", 3.0f)
              .doubleValue("c6", 4.0d)
              .textValue("c7", "5")
              .blobValue("c8", "6".getBytes(StandardCharsets.UTF_8))
              .dateValue("c9", TimeRelatedColumnEncodingUtils.decodeDate(123))
              .timeValue("c10", TimeRelatedColumnEncodingUtils.decodeTime(2000))
              .timestampTZValue("c11", TimeRelatedColumnEncodingUtils.decodeTimestampTZ(45)); // 构建插入语句
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        insert.timestampValue("c12", TimeRelatedColumnEncodingUtils.decodeTimestamp(67)); // 添加TIMESTAMP值
      }
      transactionalInsert(insert.build()); // 插入数据

      // Act
      admin.alterColumnType(namespace1, table, "c3", DataType.TEXT); // 将c3列转换为TEXT类型
      admin.alterColumnType(namespace1, table, "c4", DataType.TEXT); // 将c4列转换为TEXT类型
      admin.alterColumnType(namespace1, table, "c5", DataType.TEXT); // 将c5列转换为TEXT类型
      admin.alterColumnType(namespace1, table, "c6", DataType.TEXT); // 将c6列转换为TEXT类型
      admin.alterColumnType(namespace1, table, "c7", DataType.TEXT); // 将c7列转换为TEXT类型
      admin.alterColumnType(namespace1, table, "c8", DataType.TEXT); // 将c8列转换为TEXT类型
      admin.alterColumnType(namespace1, table, "c9", DataType.TEXT); // 将c9列转换为TEXT类型
      admin.alterColumnType(namespace1, table, "c10", DataType.TEXT); // 将c10列转换为TEXT类型
      admin.alterColumnType(namespace1, table, "c11", DataType.TEXT); // 将c11列转换为TEXT类型
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        admin.alterColumnType(namespace1, table, "c12", DataType.TEXT); // 将c12列转换为TEXT类型
      }

      // Assert
      TableMetadata.Builder expectedTableMetadataBuilder =
          TableMetadata.newBuilder()
              .addColumn("c1", DataType.INT)
              .addColumn("c2", DataType.INT)
              .addColumn("c3", DataType.TEXT)
              .addColumn("c4", DataType.TEXT)
              .addColumn("c5", DataType.TEXT)
              .addColumn("c6", DataType.TEXT)
              .addColumn("c7", DataType.TEXT)
              .addColumn("c8", DataType.TEXT)
              .addColumn("c9", DataType.TEXT)
              .addColumn("c10", DataType.TEXT)
              .addColumn("c11", DataType.TEXT)
              .addPartitionKey("c1")
              .addClusteringKey("c2", Scan.Ordering.Order.ASC); // 构建预期的表元数据
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        expectedTableMetadataBuilder.addColumn("c12", DataType.TEXT); // 添加TEXT列
      }
      TableMetadata expectedTableMetadata = expectedTableMetadataBuilder.build(); // 构建预期的表元数据
      assertThat(admin.getTableMetadata(namespace1, table)).isEqualTo(expectedTableMetadata); // 断言表元数据与预期一致
    } finally {
      admin.dropTable(namespace1, table, true); // 清理测试数据，删除表
    }
  }

  @Test
  public void alterColumnType_WideningConversion_ShouldAlterColumnTypesCorrectly()
      throws ExecutionException, IOException, TransactionException { // 测试列类型的扩展转换功能，验证数据转换正确
    // Use a separate table name to avoid hitting the stale cache, which can cause test failure when
    // executing DMLs
    String table = "table_for_alter_2"; // 使用单独的表名以避免缓存问题

    try {
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata.Builder currentTableMetadataBuilder =
          TableMetadata.newBuilder()
              .addColumn("c1", DataType.INT)
              .addColumn("c2", DataType.INT)
              .addColumn("c3", DataType.INT)
              .addColumn("c4", DataType.FLOAT)
              .addPartitionKey("c1")
              .addClusteringKey("c2", Scan.Ordering.Order.ASC); // 构建表元数据
      TableMetadata currentTableMetadata = currentTableMetadataBuilder.build(); // 构建表元数据
      admin.createTable(namespace1, table, currentTableMetadata, options); // 创建表
      int expectedColumn3Value = 1; // 设置c3列的预期值
      float expectedColumn4Value = 4.0f; // 设置c4列的预期值

      InsertBuilder.Buildable insert =
          Insert.newBuilder()
              .namespace(namespace1)
              .table(table)
              .partitionKey(Key.ofInt("c1", 1))
              .clusteringKey(Key.ofInt("c2", 2))
              .intValue("c3", expectedColumn3Value)
              .floatValue("c4", expectedColumn4Value); // 构建插入语句
      transactionalInsert(insert.build()); // 插入数据

      // Act
      admin.alterColumnType(namespace1, table, "c3", DataType.BIGINT); // 将c3列从INT转换为BIGINT
      admin.alterColumnType(namespace1, table, "c4", DataType.DOUBLE); // 将c4列从FLOAT转换为DOUBLE

      // Wait for cache expiry
      Uninterruptibles.sleepUninterruptibly(1, TimeUnit.SECONDS); // 等待缓存过期

      // Assert
      TableMetadata.Builder expectedTableMetadataBuilder =
          TableMetadata.newBuilder()
              .addColumn("c1", DataType.INT)
              .addColumn("c2", DataType.INT)
              .addColumn("c3", DataType.BIGINT)
              .addColumn("c4", DataType.DOUBLE)
              .addPartitionKey("c1")
              .addClusteringKey("c2", Scan.Ordering.Order.ASC); // 构建预期的表元数据
      TableMetadata expectedTableMetadata = expectedTableMetadataBuilder.build(); // 构建预期的表元数据
      assertThat(admin.getTableMetadata(namespace1, table)).isEqualTo(expectedTableMetadata); // 断言表元数据与预期一致
      Scan scan =
          Scan.newBuilder()
              .namespace(namespace1)
              .table(table)
              .partitionKey(Key.ofInt("c1", 1))
              .build(); // 构建扫描语句
      List<Result> results = transactionalScan(scan); // 扫描表获取数据
      assertThat(results).hasSize(1); // 断言结果数量为1
      Result result = results.get(0); // 获取第一个结果
      assertThat(result.getBigInt("c3")).isEqualTo(expectedColumn3Value); // 断言c3列的值与预期一致
      assertThat(result.getDouble("c4")).isEqualTo(expectedColumn4Value); // 断言c4列的值与预期一致
    } finally {
      admin.dropTable(namespace1, table, true); // 清理测试数据，删除表
    }
  }

  @Test
  public void alterColumnType_ForPrimaryKeyOrIndexKeyColumn_ShouldThrowIllegalArgumentException()
      throws ExecutionException { // 测试修改主键或索引键列的类型功能，验证抛出IllegalArgumentException
    try {
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata currentTableMetadata =
          TableMetadata.newBuilder()
              .addColumn("c1", DataType.INT)
              .addColumn("c2", DataType.INT)
              .addColumn("c3", DataType.INT)
              .addPartitionKey("c1")
              .addClusteringKey("c2")
              .addSecondaryIndex("c3")
              .build(); // 构建带主键和索引的表元数据
      admin.createTable(namespace1, TABLE4, currentTableMetadata, options); // 创建表

      // Act Assert
      assertThatThrownBy(() -> admin.alterColumnType(namespace1, TABLE4, "c1", DataType.TEXT))
          .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
      assertThatThrownBy(() -> admin.alterColumnType(namespace1, TABLE4, "c2", DataType.TEXT))
          .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
      assertThatThrownBy(() -> admin.alterColumnType(namespace1, TABLE4, "c3", DataType.TEXT))
          .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
    } finally {
      admin.dropTable(namespace1, TABLE4, true); // 清理测试数据，删除表
    }
  }

  @Test
  public void renameTable_ForExistingTable_ShouldRenameTableCorrectly() throws ExecutionException { // 测试重命名已存在的表功能，验证表重命名成功
    String newTableName = "new" + TABLE4; // 构建新表名
    try {
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata tableMetadata =
          TableMetadata.newBuilder()
              .addColumn("c1", DataType.INT)
              .addColumn("c2", DataType.INT)
              .addPartitionKey("c1")
              .build(); // 构建表元数据
      admin.createTable(namespace1, TABLE4, tableMetadata, options); // 创建表

      // Act
      admin.renameTable(namespace1, TABLE4, newTableName); // 重命名表

      // Assert
      assertThat(admin.tableExists(namespace1, TABLE4)).isFalse(); // 断言旧表名不存在
      assertThat(admin.tableExists(namespace1, newTableName)).isTrue(); // 断言新表名存在
      assertThat(admin.getTableMetadata(namespace1, newTableName)).isEqualTo(tableMetadata); // 断言表元数据与预期一致
    } finally {
      admin.dropTable(namespace1, TABLE4, true); // 清理测试数据，删除旧表
      admin.dropTable(namespace1, newTableName, true); // 清理测试数据，删除新表
    }
  }

  @Test
  public void renameTable_ForNonExistingTable_ShouldThrowIllegalArgumentException() { // 测试重命名不存在的表功能，验证抛出IllegalArgumentException
    // Arrange

    // Act Assert
    assertThatThrownBy(() -> admin.renameTable(namespace1, TABLE4, "newTableName"))
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
  }

  @Test
  public void renameTable_IfNewTableNameAlreadyExists_ShouldThrowIllegalArgumentException()
      throws ExecutionException { // 测试重命名表为新表名已存在功能，验证抛出IllegalArgumentException
    String newTableName = "new" + TABLE4; // 构建新表名
    try {
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata tableMetadata =
          TableMetadata.newBuilder()
              .addColumn("c1", DataType.INT)
              .addColumn("c2", DataType.INT)
              .addPartitionKey("c1")
              .build(); // 构建表元数据
      admin.createTable(namespace1, TABLE4, tableMetadata, options); // 创建旧表
      admin.createTable(namespace1, newTableName, tableMetadata, options); // 创建新表

      // Act Assert
      assertThatThrownBy(() -> admin.renameTable(namespace1, TABLE4, newTableName))
          .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
    } finally {
      admin.dropTable(namespace1, TABLE4, true); // 清理测试数据，删除旧表
      admin.dropTable(namespace1, newTableName, true); // 清理测试数据，删除新表
    }
  }

  @Test
  public void renameTable_ForExistingTableWithIndexes_ShouldRenameTableAndIndexesCorrectly()
      throws ExecutionException { // 测试重命名带索引的表功能，验证表和索引都被重命名
    String newTableName = "new" + TABLE4; // 构建新表名
    try {
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata tableMetadata =
          TableMetadata.newBuilder()
              .addColumn("c1", DataType.INT)
              .addColumn("c2", DataType.INT)
              .addColumn("c3", DataType.INT)
              .addPartitionKey("c1")
              .addSecondaryIndex("c2")
              .addSecondaryIndex("c3")
              .build(); // 构建带索引的表元数据
      admin.createTable(namespace1, TABLE4, tableMetadata, options); // 创建表

      // Act
      admin.renameTable(namespace1, TABLE4, newTableName); // 重命名表

      // Assert
      assertThat(admin.tableExists(namespace1, TABLE4)).isFalse(); // 断言旧表名不存在
      assertThat(admin.tableExists(namespace1, newTableName)).isTrue(); // 断言新表名存在
      assertThat(admin.getTableMetadata(namespace1, newTableName)).isEqualTo(tableMetadata); // 断言表元数据与预期一致
      assertThat(admin.indexExists(namespace1, newTableName, "c2")).isTrue(); // 断言c2索引存在
      assertThat(admin.indexExists(namespace1, newTableName, "c3")).isTrue(); // 断言c3索引存在
      assertThatCode(() -> admin.dropIndex(namespace1, newTableName, "c2"))
          .doesNotThrowAnyException(); // 断言可以删除c2索引
      assertThatCode(() -> admin.dropIndex(namespace1, newTableName, "c3"))
          .doesNotThrowAnyException(); // 断言可以删除c3索引
    } finally {
      admin.dropTable(namespace1, TABLE4, true); // 清理测试数据，删除旧表
      admin.dropTable(namespace1, newTableName, true); // 清理测试数据，删除新表
    }
  }

  @Test
  public void renameTable_IfOnlyOneTableExists_ShouldRenameTableCorrectly()
      throws ExecutionException { // 测试重命名命名空间中唯一的表功能，验证表重命名成功
    String newTableName = "new" + TABLE4; // 构建新表名
    try {
      // Arrange
      admin.createNamespace(namespace3); // 创建命名空间
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata tableMetadata =
          TableMetadata.newBuilder()
              .addColumn("c1", DataType.INT)
              .addColumn("c2", DataType.INT)
              .addPartitionKey("c1")
              .build(); // 构建表元数据
      admin.createTable(namespace3, TABLE4, tableMetadata, options); // 创建表

      // Act
      admin.renameTable(namespace3, TABLE4, newTableName); // 重命名表

      // Assert
      assertThat(admin.tableExists(namespace3, TABLE4)).isFalse(); // 断言旧表名不存在
      assertThat(admin.tableExists(namespace3, newTableName)).isTrue(); // 断言新表名存在
      assertThat(admin.getTableMetadata(namespace3, newTableName)).isEqualTo(tableMetadata); // 断言表元数据与预期一致
    } finally {
      admin.dropTable(namespace3, TABLE4, true); // 清理测试数据，删除旧表
      admin.dropTable(namespace3, newTableName, true); // 清理测试数据，删除新表
      admin.dropNamespace(namespace3, true); // 清理测试数据，删除命名空间
    }
  }

  @Test
  public void createCoordinatorTables_ShouldCreateCoordinatorTablesCorrectly()
      throws ExecutionException { // 测试创建协调器表功能，验证协调器表创建成功
    // Arrange
    admin.dropCoordinatorTables(); // 删除协调器表

    // Act
    admin.createCoordinatorTables(getCreationOptions()); // 创建协调器表

    // Assert
    assertThat(admin.coordinatorTablesExist()).isTrue(); // 断言协调器表存在
  }

  @Test
  public void
      createCoordinatorTables_CoordinatorTablesAlreadyExist_ShouldThrowIllegalArgumentException() { // 测试创建已存在的协调器表功能，验证抛出IllegalArgumentException
    // Arrange

    // Act Assert
    assertThatThrownBy(() -> admin.createCoordinatorTables(getCreationOptions()))
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
  }

  @Test
  public void
      createCoordinatorTables_IfNotExist_CoordinatorTablesAlreadyExist_ShouldNotThrowAnyException() { // 测试使用ifNotExist参数创建已存在的协调器表功能，验证不抛出异常
    // Arrange

    // Act Assert
    assertThatCode(() -> admin.createCoordinatorTables(true, getCreationOptions()))
        .doesNotThrowAnyException(); // 断言不抛出任何异常
  }

  @Test
  public void dropCoordinatorTables_ShouldDropCoordinatorTablesCorrectly()
      throws ExecutionException { // 测试删除协调器表功能，验证协调器表删除成功
    try {
      // Arrange

      // Act
      admin.dropCoordinatorTables(); // 删除协调器表

      // Assert
      assertThat(admin.coordinatorTablesExist()).isFalse(); // 断言协调器表不存在
    } finally {
      admin.createCoordinatorTables(true, getCreationOptions()); // 清理测试数据，创建协调器表
    }
  }

  @Test
  public void
      dropCoordinatorTables_CoordinatorTablesDoNotExist_ShouldThrowIllegalArgumentException()
          throws ExecutionException { // 测试删除不存在的协调器表功能，验证抛出IllegalArgumentException
    try {
      // Arrange
      admin.dropCoordinatorTables(); // 删除协调器表

      // Act Assert
      assertThatThrownBy(() -> admin.dropCoordinatorTables())
          .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
    } finally {
      admin.createCoordinatorTables(true, getCreationOptions()); // 清理测试数据，创建协调器表
    }
  }

  @Test
  public void dropCoordinatorTables_IfExist_CoordinatorTablesDoNotExist_ShouldNotThrowAnyException()
      throws ExecutionException { // 测试使用ifExist参数删除不存在的协调器表功能，验证不抛出异常
    try {
      // Arrange
      admin.dropCoordinatorTables(); // 删除协调器表

      // Act Assert
      assertThatCode(() -> admin.dropCoordinatorTables(true)).doesNotThrowAnyException(); // 断言不抛出任何异常
    } finally {
      admin.createCoordinatorTables(true, getCreationOptions()); // 清理测试数据，创建协调器表
    }
  }

  @Test
  public void getNamespaceNames_ShouldReturnCreatedNamespaces() throws ExecutionException { // 测试获取命名空间名称列表功能，验证返回的命名空间名称正确
    // Arrange

    // Act
    Set<String> namespaces = admin.getNamespaceNames(); // 获取命名空间名称列表

    // Assert
    assertThat(namespaces).containsOnly(namespace1, namespace2, systemNamespaceName); // 断言命名空间名称列表与预期一致
  }

  @Test
  public void
      upgrade_WhenMetadataTableExistsButNotNamespacesTable_ShouldCreateNamespacesTableAndImportExistingNamespaces()
          throws Exception { // 测试升级功能，当元数据表存在但命名空间表不存在时，创建命名空间表并导入现有命名空间
    AdminTestUtils adminTestUtils = getAdminTestUtils(getTestName()); // 获取管理员测试工具实例
    try {
      // Arrange
      adminTestUtils.dropNamespacesTable(); // 删除命名空间表

      // Act
      admin.upgrade(getCreationOptions()); // 执行升级操作

      // Assert
      assertThat(admin.getNamespaceNames())
          .containsOnly(namespace1, namespace2, systemNamespaceName); // 断言命名空间名称列表与预期一致
    } finally {
      adminTestUtils.close(); // 关闭管理员测试工具
    }
  }

  protected boolean isIndexOnBooleanColumnSupported() { // 检查存储后端是否支持为BOOLEAN列创建索引
    return true; // 默认返回true，子类可重写
  }

  protected boolean isIndexOnBlobColumnSupported() { // 检查存储后端是否支持为BLOB列创建索引
    return true; // 默认返回true，子类可重写
  }

  protected boolean isTimestampTypeSupported() { // 检查存储后端是否支持TIMESTAMP类型
    return true; // 默认返回true，子类可重写
  }

  protected boolean isCreateIndexOnTextColumnEnabled() { // 检查是否允许为TEXT列创建索引
    return true; // 默认返回true，子类可重写
  }

  protected abstract void transactionalInsert(Insert insert) throws TransactionException; // 抽象方法，由子类实现以执行事务性插入操作

  protected abstract List<Result> transactionalScan(Scan scan) throws TransactionException; // 抽象方法，由子类实现以执行事务性扫描操作
}