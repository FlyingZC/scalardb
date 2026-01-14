package com.scalar.db.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.common.util.concurrent.Uninterruptibles;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.DataType;
import com.scalar.db.io.Key;
import com.scalar.db.service.StorageFactory;
import com.scalar.db.util.AdminTestUtils;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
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

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 使用JUnit5的PER_CLASS生命周期,确保测试实例在所有测试方法之间共享
public abstract class DistributedStorageAdminIntegrationTestBase { // 分布式存储管理员集成测试基类,用于测试DistributedStorageAdmin的各种操作,包括命名空间、表、索引、列的创建、删除、修改等功能
  private static final Logger logger =
      LoggerFactory.getLogger(DistributedStorageAdminIntegrationTestBase.class); // 日志记录器,用于记录测试过程中的信息和异常

  private static final String TEST_NAME = "storage_admin"; // 测试名称,用于生成唯一的命名空间和表名
  private static final String NAMESPACE1 = "int_test_" + TEST_NAME + "1"; // 第一个测试命名空间的名称
  private static final String NAMESPACE2 = "int_test_" + TEST_NAME + "2"; // 第二个测试命名空间的名称
  private static final String NAMESPACE3 = "int_test_" + TEST_NAME + "3"; // 第三个测试命名空间的名称,用于临时测试
  private static final String TABLE1 = "test_table1"; // 第一个测试表的名称
  private static final String TABLE2 = "test_table2"; // 第二个测试表的名称
  private static final String TABLE3 = "test_table3"; // 第三个测试表的名称
  private static final String TABLE4 = "test_table4"; // 第四个测试表的名称,用于临时测试
  private static final String COL_NAME1 = "c1"; // 第一个列名
  private static final String COL_NAME2 = "c2"; // 第二个列名
  private static final String COL_NAME3 = "c3"; // 第三个列名
  private static final String COL_NAME4 = "c4"; // 第四个列名
  private static final String COL_NAME5 = "c5"; // 第五个列名
  private static final String COL_NAME6 = "c6"; // 第六个列名
  private static final String COL_NAME7 = "c7"; // 第七个列名
  private static final String COL_NAME8 = "c8"; // 第八个列名
  private static final String COL_NAME9 = "c9"; // 第九个列名
  private static final String COL_NAME10 = "c10"; // 第十个列名
  private static final String COL_NAME11 = "c11"; // 第十一个列名
  private static final String COL_NAME12 = "c12"; // 第十二个列名
  private static final String COL_NAME13 = "c13"; // 第十三个列名
  private static final String COL_NAME14 = "c14"; // 第十四个列名
  private static final String COL_NAME15 = "c15"; // 第十五个列名
  protected StorageFactory storageFactory; // 存储工厂,用于创建DistributedStorage和DistributedStorageAdmin实例
  protected DistributedStorageAdmin admin; // 分布式存储管理员,用于执行命名空间和表的管理操作
  private String namespace1; // 第一个命名空间的实际名称
  private String namespace2; // 第二个命名空间的实际名称
  private String namespace3; // 第三个命名空间的实际名称
  private String systemNamespaceName; // 系统命名空间的名称,用于存储元数据

  @BeforeAll // 在所有测试方法执行前执行,用于初始化测试环境
  public void beforeAll() throws Exception { // 测试前置处理方法,初始化存储工厂、管理员和测试数据
    initialize(getTestName()); // 调用子类的初始化方法
    Properties properties = getProperties(getTestName()); // 获取测试配置属性
    storageFactory = StorageFactory.create(properties); // 创建存储工厂实例
    admin = storageFactory.getStorageAdmin(); // 获取分布式存储管理员实例
    namespace1 = getNamespace1(); // 获取第一个命名空间名称
    namespace2 = getNamespace2(); // 获取第二个命名空间名称
    namespace3 = getNamespace3(); // 获取第三个命名空间名称
    systemNamespaceName = DatabaseConfig.getSystemNamespaceName(properties); // 获取系统命名空间名称
    createTables(); // 创建测试所需的表
  }

  protected void initialize(String testName) throws Exception {} // 初始化方法,由子类重写以执行特定的初始化逻辑

  protected abstract Properties getProperties(String testName); // 抽象方法,由子类实现以返回测试配置属性

  protected String getTestName() { // 获取测试名称
    return TEST_NAME; // 返回默认的测试名称
  }

  protected String getNamespace1() { // 获取第一个命名空间名称
    return NAMESPACE1; // 返回第一个命名空间的常量名称
  }

  protected String getNamespace2() { // 获取第二个命名空间名称
    return NAMESPACE2; // 返回第二个命名空间的常量名称
  }

  protected String getNamespace3() { // 获取第三个命名空间名称
    return NAMESPACE3; // 返回第三个命名空间的常量名称
  }

  protected String getTable1() { // 获取第一个表名称
    return TABLE1; // 返回第一个表的常量名称
  }

  protected String getTable2() { // 获取第二个表名称
    return TABLE2; // 返回第二个表的常量名称
  }

  protected String getTable3() { // 获取第三个表名称
    return TABLE3; // 返回第三个表的常量名称
  }

  protected String getTable4() { // 获取第四个表名称
    return TABLE4; // 返回第四个表的常量名称
  }

  protected String getColumnName1() { // 获取第一个列名称
    return COL_NAME1; // 返回第一个列的常量名称
  }

  protected String getColumnName2() { // 获取第二个列名称
    return COL_NAME2; // 返回第二个列的常量名称
  }

  protected String getColumnName3() { // 获取第三个列名称
    return COL_NAME3; // 返回第三个列的常量名称
  }

  protected String getColumnName4() { // 获取第四个列名称
    return COL_NAME4; // 返回第四个列的常量名称
  }

  protected String getColumnName5() { // 获取第五个列名称
    return COL_NAME5; // 返回第五个列的常量名称
  }

  protected String getColumnName6() { // 获取第六个列名称
    return COL_NAME6; // 返回第六个列的常量名称
  }

  protected String getColumnName7() { // 获取第七个列名称
    return COL_NAME7; // 返回第七个列的常量名称
  }

  protected String getColumnName8() { // 获取第八个列名称
    return COL_NAME8; // 返回第八个列的常量名称
  }

  protected String getColumnName9() { // 获取第九个列名称
    return COL_NAME9; // 返回第九个列的常量名称
  }

  protected String getColumnName10() { // 获取第十个列名称
    return COL_NAME10; // 返回第十个列的常量名称
  }

  protected String getColumnName11() { // 获取第十一个列名称
    return COL_NAME11; // 返回第十一个列的常量名称
  }

  protected String getColumnName12() { // 获取第十二个列名称
    return COL_NAME12; // 返回第十二个列的常量名称
  }

  protected String getColumnName13() { // 获取第十三个列名称
    return COL_NAME13; // 返回第十三个列的常量名称
  }

  protected String getColumnName14() { // 获取第十四个列名称
    return COL_NAME14; // 返回第十四个列的常量名称
  }

  protected String getColumnName15() { // 获取第十五个列名称
    return COL_NAME15; // 返回第十五个列的常量名称
  }

  protected TableMetadata getTableMetadata() { // 获取测试表的元数据,包含所有支持的数据类型列
    return TableMetadata.newBuilder() // 创建表元数据构建器
        .addColumn(getColumnName1(), DataType.INT) // 添加INT类型的列
        .addColumn(getColumnName2(), DataType.TEXT) // 添加TEXT类型的列
        .addColumn(getColumnName3(), DataType.TEXT) // 添加TEXT类型的列
        .addColumn(getColumnName4(), DataType.INT) // 添加INT类型的列
        .addColumn(getColumnName5(), DataType.INT) // 添加INT类型的列
        .addColumn(getColumnName6(), DataType.TEXT) // 添加TEXT类型的列
        .addColumn(getColumnName7(), DataType.BIGINT) // 添加BIGINT类型的列
        .addColumn(getColumnName8(), DataType.FLOAT) // 添加FLOAT类型的列
        .addColumn(getColumnName9(), DataType.DOUBLE) // 添加DOUBLE类型的列
        .addColumn(getColumnName10(), DataType.BOOLEAN) // 添加BOOLEAN类型的列
        .addColumn(getColumnName11(), DataType.BLOB) // 添加BLOB类型的列
        .addColumn(getColumnName12(), DataType.DATE) // 添加DATE类型的列
        .addColumn(getColumnName13(), DataType.TIME) // 添加TIME类型的列
        .addColumn(getColumnName14(), DataType.TIMESTAMPTZ) // 添加TIMESTAMPTZ类型的列
        .addPartitionKey(getColumnName2()) // 添加分区键
        .addPartitionKey(getColumnName1()) // 添加分区键
        .addClusteringKey(getColumnName4(), Scan.Ordering.Order.ASC) // 添加升序聚类键
        .addClusteringKey(getColumnName3(), Scan.Ordering.Order.DESC) // 添加降序聚类键
        .addSecondaryIndex(getColumnName5()) // 添加二级索引
        .addSecondaryIndex(getColumnName6()) // 添加二级索引
        .build(); // 构建表元数据
  }

  private void createTables() throws ExecutionException { // 创建测试所需的命名空间和表
    Map<String, String> options = getCreationOptions(); // 获取创建选项
    for (String namespace : Arrays.asList(namespace1, namespace2)) { // 遍历命名空间列表
      admin.createNamespace(namespace, true, options); // 创建命名空间,如果已存在则不抛出异常
      for (String table : Arrays.asList(getTable1(), getTable2(), getTable3())) { // 遍历表列表
        admin.createTable(namespace, table, getTableMetadata(), true, options); // 创建表,如果已存在则不抛出异常
      }
    }
  }

  protected Map<String, String> getCreationOptions() { // 获取创建选项,由子类重写以提供特定的创建参数
    return Collections.emptyMap(); // 返回空的选项映射
  }

  protected abstract AdminTestUtils getAdminTestUtils(String testName); // 抽象方法,由子类实现以返回管理员测试工具

  @AfterAll // 在所有测试方法执行后执行,用于清理测试环境
  public void afterAll() throws Exception { // 测试后置处理方法,清理测试数据并关闭资源
    try {
      dropTables(); // 删除测试表
    } catch (Exception e) {
      logger.warn("Failed to drop tables", e); // 记录删除表失败的警告
    }

    try {
      if (admin != null) { // 检查管理员是否不为空
        admin.close(); // 关闭管理员
      }
    } catch (Exception e) {
      logger.warn("Failed to close admin", e); // 记录关闭管理员失败的警告
    }
  }

  private void dropTables() throws ExecutionException { // 删除测试表和命名空间
    for (String namespace : Arrays.asList(namespace1, namespace2)) { // 遍历命名空间列表
      for (String table : Arrays.asList(getTable1(), getTable2(), getTable3())) { // 遍历表列表
        admin.dropTable(namespace, table); // 删除表
      }
      admin.dropNamespace(namespace); // 删除命名空间
    }
  }

  @Test // 测试方法注解
  public void getTableMetadata_CorrectTableGiven_ShouldReturnCorrectMetadata() // 测试获取表元数据的功能,验证返回的元数据是否正确
      throws ExecutionException {
    // Arrange // 准备测试数据
    if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
      admin.addNewColumnToTable(namespace1, getTable1(), getColumnName15(), DataType.TIMESTAMP); // 添加TIMESTAMP类型的列
    }

    // Act // 执行测试操作
    TableMetadata tableMetadata = admin.getTableMetadata(namespace1, getTable1()); // 获取表元数据

    // Assert // 验证测试结果
    assertThat(tableMetadata).isNotNull(); // 断言表元数据不为空

    assertThat(tableMetadata.getPartitionKeyNames().size()).isEqualTo(2); // 断言分区键数量为2
    Iterator<String> iterator = tableMetadata.getPartitionKeyNames().iterator(); // 获取分区键迭代器
    assertThat(iterator.next()).isEqualTo(getColumnName2()); // 断言第一个分区键名称
    assertThat(iterator.next()).isEqualTo(getColumnName1()); // 断言第二个分区键名称

    assertThat(tableMetadata.getClusteringKeyNames().size()).isEqualTo(2); // 断言聚类键数量为2
    iterator = tableMetadata.getClusteringKeyNames().iterator(); // 获取聚类键迭代器
    assertThat(iterator.next()).isEqualTo(getColumnName4()); // 断言第一个聚类键名称
    assertThat(iterator.next()).isEqualTo(getColumnName3()); // 断言第二个聚类键名称

    if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
      assertThat(tableMetadata.getColumnNames().size()).isEqualTo(15); // 断言列数量为15
    } else {
      assertThat(tableMetadata.getColumnNames().size()).isEqualTo(14); // 断言列数量为14
    }

    assertThat(tableMetadata.getColumnNames().contains(getColumnName1())).isTrue(); // 断言包含第一个列
    assertThat(tableMetadata.getColumnNames().contains(getColumnName2())).isTrue(); // 断言包含第二个列
    assertThat(tableMetadata.getColumnNames().contains(getColumnName3())).isTrue(); // 断言包含第三个列
    assertThat(tableMetadata.getColumnNames().contains(getColumnName4())).isTrue(); // 断言包含第四个列
    assertThat(tableMetadata.getColumnNames().contains(getColumnName5())).isTrue(); // 断言包含第五个列
    assertThat(tableMetadata.getColumnNames().contains(getColumnName6())).isTrue(); // 断言包含第六个列
    assertThat(tableMetadata.getColumnNames().contains(getColumnName7())).isTrue(); // 断言包含第七个列
    assertThat(tableMetadata.getColumnNames().contains(getColumnName8())).isTrue(); // 断言包含第八个列
    assertThat(tableMetadata.getColumnNames().contains(getColumnName9())).isTrue(); // 断言包含第九个列
    assertThat(tableMetadata.getColumnNames().contains(getColumnName10())).isTrue(); // 断言包含第十个列
    assertThat(tableMetadata.getColumnNames().contains(getColumnName11())).isTrue(); // 断言包含第十一个列
    assertThat(tableMetadata.getColumnNames().contains(getColumnName12())).isTrue(); // 断言包含第十二个列
    assertThat(tableMetadata.getColumnNames().contains(getColumnName13())).isTrue(); // 断言包含第十三个列
    assertThat(tableMetadata.getColumnNames().contains(getColumnName14())).isTrue(); // 断言包含第十四个列
    if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
      assertThat(tableMetadata.getColumnNames().contains(getColumnName15())).isTrue(); // 断言包含第十五个列
    }

    assertThat(tableMetadata.getColumnDataType(getColumnName1())).isEqualTo(DataType.INT); // 断言第一个列的数据类型为INT
    assertThat(tableMetadata.getColumnDataType(getColumnName2())).isEqualTo(DataType.TEXT); // 断言第二个列的数据类型为TEXT
    assertThat(tableMetadata.getColumnDataType(getColumnName3())).isEqualTo(DataType.TEXT); // 断言第三个列的数据类型为TEXT
    assertThat(tableMetadata.getColumnDataType(getColumnName4())).isEqualTo(DataType.INT); // 断言第四个列的数据类型为INT
    assertThat(tableMetadata.getColumnDataType(getColumnName5())).isEqualTo(DataType.INT); // 断言第五个列的数据类型为INT
    assertThat(tableMetadata.getColumnDataType(getColumnName6())).isEqualTo(DataType.TEXT); // 断言第六个列的数据类型为TEXT
    assertThat(tableMetadata.getColumnDataType(getColumnName7())).isEqualTo(DataType.BIGINT); // 断言第七个列的数据类型为BIGINT
    assertThat(tableMetadata.getColumnDataType(getColumnName8())).isEqualTo(DataType.FLOAT); // 断言第八个列的数据类型为FLOAT
    assertThat(tableMetadata.getColumnDataType(getColumnName9())).isEqualTo(DataType.DOUBLE); // 断言第九个列的数据类型为DOUBLE
    assertThat(tableMetadata.getColumnDataType(getColumnName10())).isEqualTo(DataType.BOOLEAN); // 断言第十个列的数据类型为BOOLEAN
    assertThat(tableMetadata.getColumnDataType(getColumnName11())).isEqualTo(DataType.BLOB); // 断言第十一个列的数据类型为BLOB
    assertThat(tableMetadata.getColumnDataType(getColumnName12())).isEqualTo(DataType.DATE); // 断言第十二个列的数据类型为DATE
    assertThat(tableMetadata.getColumnDataType(getColumnName13())).isEqualTo(DataType.TIME); // 断言第十三个列的数据类型为TIME
    assertThat(tableMetadata.getColumnDataType(getColumnName14())).isEqualTo(DataType.TIMESTAMPTZ); // 断言第十四个列的数据类型为TIMESTAMPTZ
    if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
      assertThat(tableMetadata.getColumnDataType(getColumnName15())).isEqualTo(DataType.TIMESTAMP); // 断言第十五个列的数据类型为TIMESTAMP
    }

    assertThat(tableMetadata.getClusteringOrder(getColumnName1())).isNull(); // 断言第一个列的聚类顺序为空
    assertThat(tableMetadata.getClusteringOrder(getColumnName2())).isNull(); // 断言第二个列的聚类顺序为空
    assertThat(tableMetadata.getClusteringOrder(getColumnName3())) // 断言第三个列的聚类顺序
        .isEqualTo(Scan.Ordering.Order.DESC); // 为降序
    assertThat(tableMetadata.getClusteringOrder(getColumnName4())) // 断言第四个列的聚类顺序
        .isEqualTo(Scan.Ordering.Order.ASC); // 为升序
    assertThat(tableMetadata.getClusteringOrder(getColumnName5())).isNull(); // 断言第五个列的聚类顺序为空
    assertThat(tableMetadata.getClusteringOrder(getColumnName6())).isNull(); // 断言第六个列的聚类顺序为空
    assertThat(tableMetadata.getClusteringOrder(getColumnName7())).isNull(); // 断言第七个列的聚类顺序为空
    assertThat(tableMetadata.getClusteringOrder(getColumnName8())).isNull(); // 断言第八个列的聚类顺序为空
    assertThat(tableMetadata.getClusteringOrder(getColumnName9())).isNull(); // 断言第九个列的聚类顺序为空
    assertThat(tableMetadata.getClusteringOrder(getColumnName10())).isNull(); // 断言第十个列的聚类顺序为空
    assertThat(tableMetadata.getClusteringOrder(getColumnName11())).isNull(); // 断言第十一个列的聚类顺序为空
    assertThat(tableMetadata.getClusteringOrder(getColumnName12())).isNull(); // 断言第十二个列的聚类顺序为空
    assertThat(tableMetadata.getClusteringOrder(getColumnName13())).isNull(); // 断言第十三个列的聚类顺序为空
    assertThat(tableMetadata.getClusteringOrder(getColumnName14())).isNull(); // 断言第十四个列的聚类顺序为空
    assertThat(tableMetadata.getClusteringOrder(getColumnName15())).isNull(); // 断言第十五个列的聚类顺序为空

    Set<String> expectedSecondaryIndexNames = getTableMetadata().getSecondaryIndexNames(); // 获取预期的二级索引名称集合
    assertThat(tableMetadata.getSecondaryIndexNames()) // 断言实际的二级索引名称集合
        .containsExactlyInAnyOrderElementsOf(expectedSecondaryIndexNames); // 与预期集合完全匹配
  }

  @Test // 测试方法注解
  public void getTableMetadata_WrongTableGiven_ShouldReturnNull() throws ExecutionException { // 测试获取不存在表的元数据,验证返回null
    // Arrange // 准备测试数据

    // Act // 执行测试操作
    TableMetadata tableMetadata = admin.getTableMetadata("wrong_ns", "wrong_table"); // 获取不存在表的元数据

    // Assert // 验证测试结果
    assertThat(tableMetadata).isNull(); // 断言表元数据为null
  }

  @Test // 测试方法注解
  public void createNamespace_ForNonExistingNamespace_ShouldCreateNamespaceProperly() // 测试创建不存在的命名空间,验证创建成功
      throws ExecutionException {
    try {
      // Arrange // 准备测试数据

      // Act // 执行测试操作
      admin.createNamespace(namespace3, getCreationOptions()); // 创建命名空间

      // Assert // 验证测试结果
      assertThat(admin.namespaceExists(namespace3)).isTrue(); // 断言命名空间存在
    } finally {
      admin.dropNamespace(namespace3, true); // 清理测试数据,删除命名空间
    }
  }

  @Test // 测试方法注解
  public void createNamespace_ForExistingNamespace_ShouldThrowIllegalArgumentException() { // 测试创建已存在的命名空间,验证抛出异常
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证异常
    assertThatThrownBy(() -> admin.createNamespace(namespace1, getCreationOptions())) // 断言创建命名空间抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
  }

  @Test // 测试方法注解
  public void createNamespace_IfNotExists_ForExistingNamespace_ShouldNotThrowAnyException() { // 测试使用ifNotExists参数创建已存在的命名空间,验证不抛出异常
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证不抛出异常
    assertThatCode(() -> admin.createNamespace(namespace1, true, getCreationOptions())) // 断言创建命名空间不抛出异常
        .doesNotThrowAnyException(); // 不抛出任何异常
  }

  @Test // 测试方法注解
  public void dropNamespace_ForNonExistingNamespace_ShouldDropNamespaceProperly() // 测试删除不存在的命名空间,验证删除成功
      throws ExecutionException {
    try {
      // Arrange // 准备测试数据
      admin.createNamespace(namespace3, getCreationOptions()); // 创建命名空间

      // Act // 执行测试操作
      admin.dropNamespace(namespace3); // 删除命名空间

      // Assert // 验证测试结果
      assertThat(admin.namespaceExists(namespace3)).isFalse(); // 断言命名空间不存在
    } finally {
      admin.dropNamespace(namespace3, true); // 清理测试数据,删除命名空间
    }
  }

  @Test // 测试方法注解
  public void dropNamespace_ForNonExistingNamespace_ShouldThrowIllegalArgumentException() { // 测试删除不存在的命名空间,验证抛出异常
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证异常
    assertThatThrownBy(() -> admin.dropNamespace(namespace3)) // 断言删除命名空间抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
  }

  @Test // 测试方法注解
  public void dropNamespace_ForNonEmptyNamespace_ShouldThrowIllegalArgumentException() // 测试删除非空命名空间,验证抛出异常
      throws ExecutionException {
    try {
      // Arrange // 准备测试数据
      admin.createNamespace(namespace3, getCreationOptions()); // 创建命名空间
      admin.createTable(namespace3, getTable1(), getTableMetadata(), getCreationOptions()); // 在命名空间中创建表

      // Act Assert // 执行测试操作并验证异常
      assertThatThrownBy(() -> admin.dropNamespace(namespace3)) // 断言删除命名空间抛出异常
          .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
    } finally {
      admin.dropTable(namespace3, getTable1(), true); // 清理测试数据,删除表
      admin.dropNamespace(namespace3, true); // 清理测试数据,删除命名空间
    }
  }

  @Test // 测试方法注解
  public void
      dropNamespace_ForNamespaceWithNonScalarDBManagedTables_ShouldThrowIllegalArgumentException() // 测试删除包含非ScalarDB管理表的命名空间,验证抛出异常
          throws Exception {
    AdminTestUtils adminTestUtils = getAdminTestUtils(getTestName()); // 获取管理员测试工具
    String nonManagedTable = "non_managed_table"; // 非管理表的名称
    try {
      // Arrange // 准备测试数据
      admin.createNamespace(namespace3, getCreationOptions()); // 创建命名空间
      admin.createTable(namespace3, nonManagedTable, getTableMetadata(), getCreationOptions()); // 创建表
      adminTestUtils.deleteMetadata(namespace3, nonManagedTable); // 删除表的元数据,使其变为非ScalarDB管理表

      // Act Assert // 执行测试操作并验证异常
      assertThatThrownBy(() -> admin.dropNamespace(namespace3)) // 断言删除命名空间抛出异常
          .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
    } finally {
      adminTestUtils.dropTable(namespace3, nonManagedTable); // 清理测试数据,删除表
      admin.dropNamespace(namespace3, true); // 清理测试数据,删除命名空间

      adminTestUtils.close(); // 关闭管理员测试工具
    }
  }

  @Test // 测试方法注解
  public void dropNamespace_IfExists_ForNonExistingNamespace_ShouldNotThrowAnyException() { // 测试使用ifExists参数删除不存在的命名空间,验证不抛出异常
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证不抛出异常
    assertThatCode(() -> admin.dropNamespace(namespace3, true)) // 断言删除命名空间不抛出异常
        .doesNotThrowAnyException(); // 不抛出任何异常
  }

  @Test // 测试方法注解
  public void createTable_ForNonExistingTable_ShouldCreateTableProperly() // 测试创建不存在的表,验证创建成功
      throws ExecutionException {
    try {
      // Arrange // 准备测试数据
      Map<String, String> options = getCreationOptions(); // 获取创建选项

      // Act // 执行测试操作
      admin.createTable(namespace1, getTable4(), getTableMetadata(), options); // 创建表

      // Assert // 验证测试结果
      assertThat(admin.tableExists(namespace1, getTable4())).isTrue(); // 断言表存在
    } finally {
      admin.dropTable(namespace1, getTable4(), true); // 清理测试数据,删除表
    }
  }

  @Test // 测试方法注解
  public void createTable_ForExistingTable_ShouldThrowIllegalArgumentException() { // 测试创建已存在的表,验证抛出异常
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证异常
    assertThatThrownBy(
            () ->
                admin.createTable(
                    namespace1, getTable1(), getTableMetadata(), getCreationOptions())) // 断言创建表抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
  }

  @Test // 测试方法注解
  public void createTable_ForNonExistingNamespace_ShouldThrowIllegalArgumentException() { // 测试在不存在的命名空间中创建表,验证抛出异常
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证异常
    assertThatThrownBy(
            () ->
                admin.createTable(
                    namespace3, getTable1(), getTableMetadata(), getCreationOptions())) // 断言创建表抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
  }

  @Test // 测试方法注解
  public void createTable_IfNotExists_ForExistingNamespace_ShouldNotThrowAnyException() { // 测试使用ifNotExists参数创建已存在的表,验证不抛出异常
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证不抛出异常
    assertThatCode(
            () ->
                admin.createTable(
                    namespace1, getTable1(), getTableMetadata(), true, getCreationOptions())) // 断言创建表不抛出异常
        .doesNotThrowAnyException(); // 不抛出任何异常
  }

  @Test // 测试方法注解
  public void dropTable_ForExistingTable_ShouldDropTableProperly() throws ExecutionException { // 测试删除存在的表,验证删除成功
    try {
      // Arrange // 准备测试数据
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      admin.createTable(namespace1, getTable4(), getTableMetadata(), options); // 创建表

      // Act // 执行测试操作
      admin.dropTable(namespace1, getTable4()); // 删除表

      // Assert // 验证测试结果
      assertThat(admin.tableExists(namespace1, getTable4())).isFalse(); // 断言表不存在
    } finally {
      admin.dropTable(namespace1, getTable4(), true); // 清理测试数据,删除表
    }
  }

  @Test // 测试方法注解
  public void dropTable_ForNonExistingTable_ShouldThrowIllegalArgumentException() { // 测试删除不存在的表,验证抛出异常
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证异常
    assertThatThrownBy(() -> admin.dropTable(namespace1, getTable4())) // 断言删除表抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
  }

  @Test // 测试方法注解
  public void dropTable_IfExists_ForNonExistingTable_ShouldNotThrowAnyException() { // 测试使用ifExists参数删除不存在的表,验证不抛出异常
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证不抛出异常
    assertThatCode(() -> admin.dropTable(namespace1, getTable4(), true)) // 断言删除表不抛出异常
        .doesNotThrowAnyException(); // 不抛出任何异常
  }

  @Test // 测试方法注解
  public void truncateTable_ShouldTruncateProperly() throws ExecutionException, IOException { // 测试清空表数据,验证清空成功
    DistributedStorage storage = null; // 声明存储实例
    try {
      // Arrange // 准备测试数据
      Key partitionKey = Key.of(getColumnName2(), "aaa", getColumnName1(), 1); // 创建分区键
      Key clusteringKey = Key.of(getColumnName4(), 2, getColumnName3(), "bbb"); // 创建聚类键
      storage = storageFactory.getStorage(); // 获取存储实例
      storage.put( // 插入数据
          Put.newBuilder() // 创建Put操作构建器
              .namespace(namespace1) // 设置命名空间
              .table(getTable1()) // 设置表名
              .partitionKey(partitionKey) // 设置分区键
              .clusteringKey(clusteringKey) // 设置聚类键
              .intValue(getColumnName5(), 3) // 设置INT类型的值
              .textValue(getColumnName6(), "ccc") // 设置TEXT类型的值
              .bigIntValue(getColumnName7(), 4L) // 设置BIGINT类型的值
              .floatValue(getColumnName8(), 1.0f) // 设置FLOAT类型的值
              .doubleValue(getColumnName9(), 1.0d) // 设置DOUBLE类型的值
              .booleanValue(getColumnName10(), true) // 设置BOOLEAN类型的值
              .blobValue(getColumnName11(), "ddd".getBytes(StandardCharsets.UTF_8)) // 设置BLOB类型的值
              .build()); // 构建Put操作

      // Act // 执行测试操作
      admin.truncateTable(namespace1, getTable1()); // 清空表数据

      // Assert // 验证测试结果
      Scanner scanner = // 创建扫描器
          storage.scan( // 扫描表
              Scan.newBuilder() // 创建Scan操作构建器
                  .namespace(namespace1) // 设置命名空间
                  .table(getTable1()) // 设置表名
                  .partitionKey(partitionKey) // 设置分区键
                  .build()); // 构建Scan操作
      assertThat(scanner.all()).isEmpty(); // 断言扫描结果为空
      scanner.close(); // 关闭扫描器
    } finally {
      if (storage != null) { // 检查存储实例不为空
        storage.close(); // 关闭存储实例
      }
    }
  }

  @Test // 测试方法注解
  public void truncateTable_ForNonExistingTable_ShouldThrowIllegalArgumentException() { // 测试清空不存在的表,验证抛出异常
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证异常
    assertThatThrownBy(() -> admin.truncateTable(namespace1, getTable4())) // 断言清空表抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
  }

  @Test // 测试方法注解
  public void getNamespaceTableNames_ShouldReturnCorrectTables() throws ExecutionException { // 测试获取命名空间中的表名列表,验证返回正确的表名
    // Arrange // 准备测试数据

    // Act // 执行测试操作
    Set<String> actual = admin.getNamespaceTableNames(namespace1); // 获取命名空间中的表名列表

    // Assert // 验证测试结果
    assertThat(actual) // 断言实际的表名集合
        .isEqualTo(new HashSet<>(Arrays.asList(getTable1(), getTable2(), getTable3()))); // 与预期集合相等
  }

  @Test // 测试方法注解
  public void namespaceExists_ShouldReturnCorrectResults() throws ExecutionException { // 测试检查命名空间是否存在,验证返回正确的结果
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证结果
    assertThat(admin.namespaceExists(namespace1)).isTrue(); // 断言第一个命名空间存在
    assertThat(admin.namespaceExists(namespace2)).isTrue(); // 断言第二个命名空间存在
    assertThat(admin.namespaceExists(namespace3)).isFalse(); // 断言第三个命名空间不存在
  }

  @Test // 测试方法注解
  public void tableExists_ShouldReturnCorrectResults() throws ExecutionException { // 测试检查表是否存在,验证返回正确的结果
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证结果
    assertThat(admin.tableExists(namespace1, getTable1())).isTrue(); // 断言第一个表存在
    assertThat(admin.tableExists(namespace1, getTable2())).isTrue(); // 断言第二个表存在
    assertThat(admin.tableExists(namespace1, getTable3())).isTrue(); // 断言第三个表存在
    assertThat(admin.tableExists(namespace1, getTable4())).isFalse(); // 断言第四个表不存在
  }

  @Test // 测试方法注解
  public void createIndex_ForAllDataTypesWithExistingData_ShouldCreateIndexesCorrectly() // 测试为所有数据类型的列创建索引,验证索引创建成功
      throws ExecutionException {
    DistributedStorage storage = null; // 声明存储实例
    try {
      // Arrange // 准备测试数据
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata.Builder metadataBuilder = // 创建表元数据构建器
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName2(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName3(), DataType.TEXT) // 添加TEXT类型的列
              .addColumn(getColumnName4(), DataType.BIGINT) // 添加BIGINT类型的列
              .addColumn(getColumnName5(), DataType.FLOAT) // 添加FLOAT类型的列
              .addColumn(getColumnName6(), DataType.DOUBLE) // 添加DOUBLE类型的列
              .addColumn(getColumnName7(), DataType.BOOLEAN) // 添加BOOLEAN类型的列
              .addColumn(getColumnName8(), DataType.BLOB) // 添加BLOB类型的列
              .addColumn(getColumnName9(), DataType.TEXT) // 添加TEXT类型的列
              .addColumn(getColumnName10(), DataType.DATE) // 添加DATE类型的列
              .addColumn(getColumnName11(), DataType.TIME) // 添加TIME类型的列
              .addColumn(getColumnName12(), DataType.TIMESTAMPTZ) // 添加TIMESTAMPTZ类型的列
              .addPartitionKey(getColumnName1()) // 添加分区键
              .addSecondaryIndex(getColumnName9()); // 添加二级索引
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        metadataBuilder = metadataBuilder.addColumn(getColumnName13(), DataType.TIMESTAMP); // 添加TIMESTAMP类型的列
      }
      TableMetadata metadata = metadataBuilder.build(); // 构建表元数据
      admin.createTable(namespace1, getTable4(), metadata, options); // 创建表
      storage = storageFactory.getStorage(); // 获取存储实例
      PutBuilder.Buildable put = // 创建Put操作构建器
          Put.newBuilder()
              .namespace(namespace1) // 设置命名空间
              .table(getTable4()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), 1)) // 设置分区键
              .intValue(getColumnName2(), 2) // 设置INT类型的值
              .textValue(getColumnName3(), "3") // 设置TEXT类型的值
              .bigIntValue(getColumnName4(), 4) // 设置BIGINT类型的值
              .floatValue(getColumnName5(), 5) // 设置FLOAT类型的值
              .doubleValue(getColumnName6(), 6) // 设置DOUBLE类型的值
              .booleanValue(getColumnName7(), true) // 设置BOOLEAN类型的值
              .blobValue(getColumnName8(), "8".getBytes(StandardCharsets.UTF_8)) // 设置BLOB类型的值
              .textValue(getColumnName9(), "9") // 设置TEXT类型的值
              .dateValue(getColumnName10(), LocalDate.of(2020, 6, 2)) // 设置DATE类型的值
              .timeValue(getColumnName11(), LocalTime.of(12, 2, 6, 123_456_000)) // 设置TIME类型的值
              .timestampTZValue( // 设置TIMESTAMPTZ类型的值
                  getColumnName12(),
                  LocalDateTime.of(LocalDate.of(2020, 6, 2), LocalTime.of(12, 2, 6, 123_000_000))
                      .toInstant(ZoneOffset.UTC));
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        put.timestampValue( // 设置TIMESTAMP类型的值
            getColumnName13(),
            LocalDateTime.of(LocalDate.of(2020, 6, 2), LocalTime.of(12, 2, 6, 123_000_000)));
      }
      storage.put(put.build()); // 执行Put操作

      // Act // 执行测试操作
      admin.createIndex(namespace1, getTable4(), getColumnName2(), options); // 为第二个列创建索引
      if (isCreateIndexOnTextColumnEnabled()) { // 检查是否允许在TEXT列上创建索引
        admin.createIndex(namespace1, getTable4(), getColumnName3(), options); // 为第三个列创建索引
      }
      admin.createIndex(namespace1, getTable4(), getColumnName4(), options); // 为第四个列创建索引
      admin.createIndex(namespace1, getTable4(), getColumnName5(), options); // 为第五个列创建索引
      admin.createIndex(namespace1, getTable4(), getColumnName6(), options); // 为第六个列创建索引
      if (isIndexOnBooleanColumnSupported()) { // 检查是否支持在BOOLEAN列上创建索引
        admin.createIndex(namespace1, getTable4(), getColumnName7(), options); // 为第七个列创建索引
      }
      if (isIndexOnBlobColumnSupported()) { // 检查是否支持在BLOB列上创建索引
        admin.createIndex(namespace1, getTable4(), getColumnName8(), options); // 为第八个列创建索引
      }
      admin.createIndex(namespace1, getTable4(), getColumnName10(), options); // 为第十个列创建索引
      admin.createIndex(namespace1, getTable4(), getColumnName11(), options); // 为第十一个列创建索引
      admin.createIndex(namespace1, getTable4(), getColumnName12(), options); // 为第十二个列创建索引
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        admin.createIndex(namespace1, getTable4(), getColumnName13(), options); // 为第十三个列创建索引
      }

      // Assert // 验证测试结果
      assertThat(admin.indexExists(namespace1, getTable4(), getColumnName2())).isTrue(); // 断言第二个列的索引存在
      if (isCreateIndexOnTextColumnEnabled()) { // 检查是否允许在TEXT列上创建索引
        assertThat(admin.indexExists(namespace1, getTable4(), getColumnName3())).isTrue(); // 断言第三个列的索引存在
      }
      assertThat(admin.indexExists(namespace1, getTable4(), getColumnName4())).isTrue(); // 断言第四个列的索引存在
      assertThat(admin.indexExists(namespace1, getTable4(), getColumnName5())).isTrue(); // 断言第五个列的索引存在
      assertThat(admin.indexExists(namespace1, getTable4(), getColumnName6())).isTrue(); // 断言第六个列的索引存在
      if (isIndexOnBooleanColumnSupported()) { // 检查是否支持在BOOLEAN列上创建索引
        assertThat(admin.indexExists(namespace1, getTable4(), getColumnName7())).isTrue(); // 断言第七个列的索引存在
      }
      if (isIndexOnBlobColumnSupported()) { // 检查是否支持在BLOB列上创建索引
        assertThat(admin.indexExists(namespace1, getTable4(), getColumnName8())).isTrue(); // 断言第八个列的索引存在
      }
      assertThat(admin.indexExists(namespace1, getTable4(), getColumnName9())).isTrue(); // 断言第九个列的索引存在
      assertThat(admin.indexExists(namespace1, getTable4(), getColumnName10())).isTrue(); // 断言第十个列的索引存在
      assertThat(admin.indexExists(namespace1, getTable4(), getColumnName11())).isTrue(); // 断言第十一个列的索引存在
      assertThat(admin.indexExists(namespace1, getTable4(), getColumnName12())).isTrue(); // 断言第十二个列的索引存在
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        assertThat(admin.indexExists(namespace1, getTable4(), getColumnName13())).isTrue(); // 断言第十三个列的索引存在
      }

      Set<String> actualSecondaryIndexNames = // 获取实际的二级索引名称集合
          admin.getTableMetadata(namespace1, getTable4()).getSecondaryIndexNames();
      assertThat(actualSecondaryIndexNames) // 断言实际的二级索引名称集合
          .contains( // 包含以下列名
              getColumnName2(),
              getColumnName4(),
              getColumnName5(),
              getColumnName9(),
              getColumnName10(),
              getColumnName11(),
              getColumnName12());
      int indexCount = 8; // 初始化索引计数为8
      if (isIndexOnBooleanColumnSupported()) { // 检查是否支持在BOOLEAN列上创建索引
        assertThat(actualSecondaryIndexNames).contains(getColumnName7()); // 断言包含第七个列
        indexCount++; // 索引计数加1
      }
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        assertThat(actualSecondaryIndexNames).contains(getColumnName13()); // 断言包含第十三个列
        indexCount++; // 索引计数加1
      }
      if (isCreateIndexOnTextColumnEnabled()) { // 检查是否允许在TEXT列上创建索引
        assertThat(actualSecondaryIndexNames).contains(getColumnName3()); // 断言包含第三个列
        indexCount++; // 索引计数加1
      }
      if (isIndexOnBlobColumnSupported()) { // 检查是否支持在BLOB列上创建索引
        assertThat(actualSecondaryIndexNames).contains(getColumnName8()); // 断言包含第八个列
        indexCount++; // 索引计数加1
      }
      assertThat(actualSecondaryIndexNames).hasSize(indexCount); // 断言二级索引数量正确

    } finally {
      admin.dropTable(namespace1, getTable4(), true); // 清理测试数据,删除表
      if (storage != null) { // 检查存储实例不为空
        storage.close(); // 关闭存储实例
      }
    }
  }

  @Test // 测试方法注解
  public void createIndex_ForNonExistingTable_ShouldThrowIllegalArgumentException() { // 测试为不存在的表创建索引,验证抛出异常
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证异常
    assertThatThrownBy(
            () ->
                admin.createIndex(
                    namespace1, "non-existing_table", getColumnName2(), getCreationOptions())) // 断言创建索引抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
  }

  @Test // 测试方法注解
  public void createIndex_ForNonExistingColumn_ShouldThrowIllegalArgumentException() { // 测试为不存在的列创建索引,验证抛出异常
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证异常
    assertThatThrownBy(
            () ->
                admin.createIndex(
                    namespace1, getTable1(), "non-existing_column", getCreationOptions())) // 断言创建索引抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
  }

  @Test // 测试方法注解
  public void createIndex_ForAlreadyExistingIndex_ShouldThrowIllegalArgumentException() // 测试为已存在索引的列创建索引,验证抛出异常
      throws ExecutionException {
    try {
      // Arrange // 准备测试数据
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata metadata = // 创建表元数据
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName2(), DataType.INT) // 添加INT类型的列
              .addPartitionKey(getColumnName1()) // 添加分区键
              .addSecondaryIndex(getColumnName2()) // 添加二级索引
              .build(); // 构建表元数据
      admin.createTable(namespace1, getTable4(), metadata, options); // 创建表

      // Act Assert // 执行测试操作并验证异常
      assertThatThrownBy(
              () ->
                  admin.createIndex(
                      namespace1, getTable4(), getColumnName2(), getCreationOptions())) // 断言创建索引抛出异常
          .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
    } finally {
      admin.dropTable(namespace1, getTable4(), true); // 清理测试数据,删除表
    }
  }

  @Test // 测试方法注解
  public void createIndex_IfNotExists_ForAlreadyExistingIndex_ShouldNotThrowAnyException() // 测试使用ifNotExists参数为已存在索引的列创建索引,验证不抛出异常
      throws ExecutionException {
    try {
      // Arrange // 准备测试数据
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata metadata = // 创建表元数据
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName2(), DataType.INT) // 添加INT类型的列
              .addPartitionKey(getColumnName1()) // 添加分区键
              .addSecondaryIndex(getColumnName2()) // 添加二级索引
              .build(); // 构建表元数据

      admin.createTable(namespace1, getTable4(), metadata, options); // 创建表

      // Act Assert // 执行测试操作并验证不抛出异常
      assertThatCode(
              () ->
                  admin.createIndex(
                      namespace1, getTable4(), getColumnName2(), true, getCreationOptions())) // 断言创建索引不抛出异常
          .doesNotThrowAnyException(); // 不抛出任何异常
    } finally {
      admin.dropTable(namespace1, getTable4(), true); // 清理测试数据,删除表
    }
  }

  @Test // 测试方法注解
  public void dropIndex_ForAllDataTypesWithExistingData_ShouldDropIndexCorrectly() // 测试删除所有数据类型列的索引,验证索引删除成功
      throws ExecutionException {
    DistributedStorage storage = null; // 声明存储实例
    try {
      // Arrange // 准备测试数据
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata.Builder metadataBuilder = // 创建表元数据构建器
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName2(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName3(), DataType.TEXT) // 添加TEXT类型的列
              .addColumn(getColumnName4(), DataType.BIGINT) // 添加BIGINT类型的列
              .addColumn(getColumnName5(), DataType.FLOAT) // 添加FLOAT类型的列
              .addColumn(getColumnName6(), DataType.DOUBLE) // 添加DOUBLE类型的列
              .addColumn(getColumnName7(), DataType.BOOLEAN) // 添加BOOLEAN类型的列
              .addColumn(getColumnName8(), DataType.BLOB) // 添加BLOB类型的列
              .addColumn(getColumnName9(), DataType.TEXT) // 添加TEXT类型的列
              .addColumn(getColumnName10(), DataType.DATE) // 添加DATE类型的列
              .addColumn(getColumnName11(), DataType.TIME) // 添加TIME类型的列
              .addColumn(getColumnName12(), DataType.TIMESTAMPTZ) // 添加TIMESTAMPTZ类型的列
              .addPartitionKey(getColumnName1()) // 添加分区键
              .addSecondaryIndex(getColumnName2()) // 添加二级索引
              .addSecondaryIndex(getColumnName3()) // 添加二级索引
              .addSecondaryIndex(getColumnName4()) // 添加二级索引
              .addSecondaryIndex(getColumnName5()) // 添加二级索引
              .addSecondaryIndex(getColumnName6()) // 添加二级索引
              .addSecondaryIndex(getColumnName9()) // 添加二级索引
              .addSecondaryIndex(getColumnName10()) // 添加二级索引
              .addSecondaryIndex(getColumnName11()) // 添加二级索引
              .addSecondaryIndex(getColumnName12()); // 添加二级索引
      if (isIndexOnBooleanColumnSupported()) { // 检查是否支持在BOOLEAN列上创建索引
        metadataBuilder.addSecondaryIndex(getColumnName7()).build(); // 添加第七个列的二级索引
      }
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        metadataBuilder.addColumn(getColumnName13(), DataType.TIMESTAMP); // 添加TIMESTAMP类型的列
        metadataBuilder.addSecondaryIndex(getColumnName13()); // 添加第十三个列的二级索引
      }
      if (isIndexOnBlobColumnSupported()) { // 检查是否支持在BLOB列上创建索引
        metadataBuilder.addSecondaryIndex(getColumnName8()); // 添加第八个列的二级索引
      }
      admin.createTable(namespace1, getTable4(), metadataBuilder.build(), options); // 创建表
      storage = storageFactory.getStorage(); // 获取存储实例
      PutBuilder.Buildable put = // 创建Put操作构建器
          Put.newBuilder()
              .namespace(namespace1) // 设置命名空间
              .table(getTable4()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), 1)) // 设置分区键
              .intValue(getColumnName2(), 2) // 设置INT类型的值
              .textValue(getColumnName3(), "3") // 设置TEXT类型的值
              .bigIntValue(getColumnName4(), 4) // 设置BIGINT类型的值
              .floatValue(getColumnName5(), 5) // 设置FLOAT类型的值
              .doubleValue(getColumnName6(), 6) // 设置DOUBLE类型的值
              .booleanValue(getColumnName7(), true) // 设置BOOLEAN类型的值
              .blobValue(getColumnName8(), "8".getBytes(StandardCharsets.UTF_8)) // 设置BLOB类型的值
              .textValue(getColumnName9(), "9") // 设置TEXT类型的值
              .dateValue(getColumnName10(), LocalDate.of(2020, 6, 2)) // 设置DATE类型的值
              .timeValue(getColumnName11(), LocalTime.of(12, 2, 6, 123_456_000)) // 设置TIME类型的值
              .timestampTZValue( // 设置TIMESTAMPTZ类型的值
                  getColumnName12(),
                  LocalDateTime.of(LocalDate.of(2020, 6, 2), LocalTime.of(12, 2, 6, 123_000_000))
                      .toInstant(ZoneOffset.UTC));
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        put.timestampValue( // 设置TIMESTAMP类型的值
            getColumnName13(),
            LocalDateTime.of(LocalDate.of(2020, 6, 2), LocalTime.of(12, 2, 6, 123_000_000)));
      }
      storage.put(put.build()); // 执行Put操作

      // Act // 执行测试操作
      admin.dropIndex(namespace1, getTable4(), getColumnName2()); // 删除第二个列的索引
      admin.dropIndex(namespace1, getTable4(), getColumnName3()); // 删除第三个列的索引
      admin.dropIndex(namespace1, getTable4(), getColumnName4()); // 删除第四个列的索引
      admin.dropIndex(namespace1, getTable4(), getColumnName5()); // 删除第五个列的索引
      admin.dropIndex(namespace1, getTable4(), getColumnName6()); // 删除第六个列的索引
      if (isIndexOnBooleanColumnSupported()) { // 检查是否支持在BOOLEAN列上创建索引
        admin.dropIndex(namespace1, getTable4(), getColumnName7()); // 删除第七个列的索引
      }
      if (isIndexOnBlobColumnSupported()) { // 检查是否支持在BLOB列上创建索引
        admin.dropIndex(namespace1, getTable4(), getColumnName8()); // 删除第八个列的索引
      }
      admin.dropIndex(namespace1, getTable4(), getColumnName10()); // 删除第十个列的索引
      admin.dropIndex(namespace1, getTable4(), getColumnName11()); // 删除第十一个列的索引
      admin.dropIndex(namespace1, getTable4(), getColumnName12()); // 删除第十二个列的索引
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        admin.dropIndex(namespace1, getTable4(), getColumnName13()); // 删除第十三个列的索引
      }

      // Assert // 验证测试结果
      assertThat(admin.indexExists(namespace1, getTable4(), getColumnName2())).isFalse(); // 断言第二个列的索引不存在
      assertThat(admin.indexExists(namespace1, getTable4(), getColumnName3())).isFalse(); // 断言第三个列的索引不存在
      assertThat(admin.indexExists(namespace1, getTable4(), getColumnName4())).isFalse(); // 断言第四个列的索引不存在
      assertThat(admin.indexExists(namespace1, getTable4(), getColumnName5())).isFalse(); // 断言第五个列的索引不存在
      assertThat(admin.indexExists(namespace1, getTable4(), getColumnName6())).isFalse(); // 断言第六个列的索引不存在
      assertThat(admin.indexExists(namespace1, getTable4(), getColumnName7())).isFalse(); // 断言第七个列的索引不存在
      assertThat(admin.indexExists(namespace1, getTable4(), getColumnName8())).isFalse(); // 断言第八个列的索引不存在
      assertThat(admin.getTableMetadata(namespace1, getTable4()).getSecondaryIndexNames()) // 断言二级索引名称集合
          .containsOnly(getColumnName9()); // 只包含第九个列
      assertThat(admin.indexExists(namespace1, getTable4(), getColumnName10())).isFalse(); // 断言第十个列的索引不存在
      assertThat(admin.indexExists(namespace1, getTable4(), getColumnName11())).isFalse(); // 断言第十一个列的索引不存在
      assertThat(admin.indexExists(namespace1, getTable4(), getColumnName12())).isFalse(); // 断言第十二个列的索引不存在
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        assertThat(admin.indexExists(namespace1, getTable4(), getColumnName13())).isFalse(); // 断言第十三个列的索引不存在
      }
    } finally {
      admin.dropTable(namespace1, getTable4(), true); // 清理测试数据,删除表
      if (storage != null) { // 检查存储实例不为空
        storage.close(); // 关闭存储实例
      }
    }
  }

  @Test // 测试方法注解
  public void dropIndex_ForNonExistingTable_ShouldThrowIllegalArgumentException() { // 测试删除不存在表的索引,验证抛出异常
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证异常
    assertThatThrownBy(() -> admin.dropIndex(namespace1, "non-existing-table", getColumnName2())) // 断言删除索引抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
  }

  @Test // 测试方法注解
  public void dropIndex_ForNonExistingIndex_ShouldThrowIllegalArgumentException() { // 测试删除不存在的索引,验证抛出异常
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证异常
    assertThatThrownBy(() -> admin.dropIndex(namespace1, getTable1(), getColumnName2())) // 断言删除索引抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
  }

  @Test // 测试方法注解
  public void dropIndex_IfExists_ForNonExistingIndex_ShouldNotThrowAnyException() { // 测试使用ifExists参数删除不存在的索引,验证不抛出异常
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证不抛出异常
    assertThatCode(() -> admin.dropIndex(namespace1, getTable1(), getColumnName2(), true)) // 断言删除索引不抛出异常
        .doesNotThrowAnyException(); // 不抛出任何异常
  }

  @Test // 测试方法注解
  public void addNewColumnToTable_AddColumnForEachExistingDataType_ShouldAddNewColumnsCorrectly() // 测试为表添加各种数据类型的新列,验证列添加成功
      throws ExecutionException {
    try {
      // Arrange // 准备测试数据
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata currentTableMetadata = // 创建当前表元数据
          TableMetadata.newBuilder()
              .addPartitionKey("pk1") // 添加分区键
              .addColumn("pk1", DataType.TEXT) // 添加TEXT类型的分区键列
              .addColumn("c1", DataType.TEXT) // 添加TEXT类型的列
              .build(); // 构建表元数据
      admin.createTable(namespace1, getTable4(), currentTableMetadata, options); // 创建表

      // Act // 执行测试操作
      admin.addNewColumnToTable(namespace1, getTable4(), "c2", DataType.TEXT); // 添加TEXT类型的列
      admin.addNewColumnToTable(namespace1, getTable4(), "c3", DataType.DOUBLE); // 添加DOUBLE类型的列
      admin.addNewColumnToTable(namespace1, getTable4(), "c4", DataType.INT); // 添加INT类型的列
      admin.addNewColumnToTable(namespace1, getTable4(), "c5", DataType.BIGINT); // 添加BIGINT类型的列
      admin.addNewColumnToTable(namespace1, getTable4(), "c6", DataType.BLOB); // 添加BLOB类型的列
      admin.addNewColumnToTable(namespace1, getTable4(), "c7", DataType.BOOLEAN); // 添加BOOLEAN类型的列
      admin.addNewColumnToTable(namespace1, getTable4(), "c8", DataType.FLOAT); // 添加FLOAT类型的列

      // Assert // 验证测试结果
      TableMetadata expectedTableMetadata = // 创建预期的表元数据
          TableMetadata.newBuilder(currentTableMetadata) // 基于当前表元数据构建
              .addColumn("c2", DataType.TEXT) // 添加TEXT类型的列
              .addColumn("c3", DataType.DOUBLE) // 添加DOUBLE类型的列
              .addColumn("c4", DataType.INT) // 添加INT类型的列
              .addColumn("c5", DataType.BIGINT) // 添加BIGINT类型的列
              .addColumn("c6", DataType.BLOB) // 添加BLOB类型的列
              .addColumn("c7", DataType.BOOLEAN) // 添加BOOLEAN类型的列
              .addColumn("c8", DataType.FLOAT) // 添加FLOAT类型的列
              .build(); // 构建表元数据
      assertThat(admin.getTableMetadata(namespace1, getTable4())).isEqualTo(expectedTableMetadata); // 断言表元数据与预期相等
    } finally {
      admin.dropTable(namespace1, getTable4(), true); // 清理测试数据,删除表
    }
  }

  @Test // 测试方法注解
  public void dropColumnFromTable_DropColumnForEachExistingDataType_ShouldDropColumnsCorrectly() // 测试删除表的各种数据类型列,验证列删除成功
      throws ExecutionException {
    try {
      // Arrange // 准备测试数据
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata.Builder currentTableMetadataBuilder = // 创建当前表元数据构建器
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName2(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName3(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName4(), DataType.BIGINT) // 添加BIGINT类型的列
              .addColumn(getColumnName5(), DataType.FLOAT) // 添加FLOAT类型的列
              .addColumn(getColumnName6(), DataType.DOUBLE) // 添加DOUBLE类型的列
              .addColumn(getColumnName7(), DataType.TEXT) // 添加TEXT类型的列
              .addColumn(getColumnName8(), DataType.BLOB) // 添加BLOB类型的列
              .addColumn(getColumnName9(), DataType.DATE) // 添加DATE类型的列
              .addColumn(getColumnName10(), DataType.TIME) // 添加TIME类型的列
              .addColumn(getColumnName11(), DataType.TIMESTAMPTZ) // 添加TIMESTAMPTZ类型的列
              .addPartitionKey(getColumnName1()) // 添加分区键
              .addClusteringKey(getColumnName2(), Scan.Ordering.Order.ASC); // 添加升序聚类键
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        currentTableMetadataBuilder.addColumn(getColumnName12(), DataType.TIMESTAMP); // 添加TIMESTAMP类型的列
      }
      TableMetadata currentTableMetadata = currentTableMetadataBuilder.build(); // 构建表元数据
      admin.createTable(namespace1, getTable4(), currentTableMetadata, options); // 创建表

      // Act // 执行测试操作
      admin.dropColumnFromTable(namespace1, getTable4(), getColumnName3()); // 删除第三个列
      admin.dropColumnFromTable(namespace1, getTable4(), getColumnName4()); // 删除第四个列
      admin.dropColumnFromTable(namespace1, getTable4(), getColumnName5()); // 删除第五个列
      admin.dropColumnFromTable(namespace1, getTable4(), getColumnName6()); // 删除第六个列
      admin.dropColumnFromTable(namespace1, getTable4(), getColumnName7()); // 删除第七个列
      admin.dropColumnFromTable(namespace1, getTable4(), getColumnName8()); // 删除第八个列
      admin.dropColumnFromTable(namespace1, getTable4(), getColumnName9()); // 删除第九个列
      admin.dropColumnFromTable(namespace1, getTable4(), getColumnName10()); // 删除第十个列
      admin.dropColumnFromTable(namespace1, getTable4(), getColumnName11()); // 删除第十一个列
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        admin.dropColumnFromTable(namespace1, getTable4(), getColumnName12()); // 删除第十二个列
      }

      // Assert // 验证测试结果
      TableMetadata.Builder expectedTableMetadataBuilder = // 创建预期的表元数据构建器
          TableMetadata.newBuilder(currentTableMetadata) // 基于当前表元数据构建
              .removeColumn(getColumnName3()) // 移除第三个列
              .removeColumn(getColumnName4()) // 移除第四个列
              .removeColumn(getColumnName5()) // 移除第五个列
              .removeColumn(getColumnName6()) // 移除第六个列
              .removeColumn(getColumnName7()) // 移除第七个列
              .removeColumn(getColumnName8()) // 移除第八个列
              .removeColumn(getColumnName9()) // 移除第九个列
              .removeColumn(getColumnName10()) // 移除第十个列
              .removeColumn(getColumnName11()); // 移除第十一个列
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        expectedTableMetadataBuilder.removeColumn(getColumnName12()); // 移除第十二个列
      }
      TableMetadata expectedTableMetadata = expectedTableMetadataBuilder.build(); // 构建表元数据
      assertThat(admin.getTableMetadata(namespace1, getTable4())).isEqualTo(expectedTableMetadata); // 断言表元数据与预期相等
    } finally {
      admin.dropTable(namespace1, getTable4(), true); // 清理测试数据,删除表
    }
  }

  @Test // 测试方法注解
  public void renameColumn_ShouldRenameColumnCorrectly() throws ExecutionException { // 测试重命名列,验证列重命名成功
    try {
      // Arrange // 准备测试数据
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata currentTableMetadata = // 创建当前表元数据
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName2(), DataType.INT) // 添加INT类型的列
              .addPartitionKey(getColumnName1()) // 添加分区键
              .build(); // 构建表元数据
      admin.createTable(namespace1, getTable4(), currentTableMetadata, options); // 创建表

      // Act // 执行测试操作
      admin.renameColumn(namespace1, getTable4(), getColumnName2(), getColumnName3()); // 重命名第二个列为第三个列

      // Assert // 验证测试结果
      TableMetadata expectedTableMetadata = // 创建预期的表元数据
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName3(), DataType.INT) // 添加INT类型的列
              .addPartitionKey(getColumnName1()) // 添加分区键
              .build(); // 构建表元数据
      assertThat(admin.getTableMetadata(namespace1, getTable4())).isEqualTo(expectedTableMetadata); // 断言表元数据与预期相等
    } finally {
      admin.dropTable(namespace1, getTable4(), true); // 清理测试数据,删除表
    }
  }

  @Test // 测试方法注解
  public void renameTable_ForExistingTable_ShouldRenameTableCorrectly() throws ExecutionException { // 测试重命名存在的表,验证表重命名成功
    String newTableName = "new" + getTable4(); // 新表名
    try {
      // Arrange // 准备测试数据
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata tableMetadata = // 创建表元数据
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName2(), DataType.INT) // 添加INT类型的列
              .addPartitionKey(getColumnName1()) // 添加分区键
              .build(); // 构建表元数据
      admin.createTable(namespace1, getTable4(), tableMetadata, options); // 创建表

      // Act // 执行测试操作
      admin.renameTable(namespace1, getTable4(), newTableName); // 重命名表

      // Assert // 验证测试结果
      assertThat(admin.tableExists(namespace1, getTable4())).isFalse(); // 断言旧表名不存在
      assertThat(admin.tableExists(namespace1, newTableName)).isTrue(); // 断言新表名存在
      assertThat(admin.getTableMetadata(namespace1, newTableName)).isEqualTo(tableMetadata); // 断言新表的元数据与预期相等
    } finally {
      admin.dropTable(namespace1, getTable4(), true); // 清理测试数据,删除旧表
      admin.dropTable(namespace1, newTableName, true); // 清理测试数据,删除新表
    }
  }

  @Test // 测试方法注解
  public void
      alterColumnType_AlterColumnTypeFromEachExistingDataTypeToText_ShouldAlterColumnTypesCorrectly() // 测试将各种数据类型列转换为TEXT类型,验证列类型转换成功
          throws ExecutionException, IOException {
    try (DistributedStorage storage = storageFactory.getStorage()) { // 使用try-with-resources自动关闭存储实例
      // Arrange // 准备测试数据
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata.Builder currentTableMetadataBuilder = // 创建当前表元数据构建器
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName2(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName3(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName4(), DataType.BIGINT) // 添加BIGINT类型的列
              .addColumn(getColumnName5(), DataType.FLOAT) // 添加FLOAT类型的列
              .addColumn(getColumnName6(), DataType.DOUBLE) // 添加DOUBLE类型的列
              .addColumn(getColumnName7(), DataType.TEXT) // 添加TEXT类型的列
              .addColumn(getColumnName8(), DataType.BLOB) // 添加BLOB类型的列
              .addColumn(getColumnName9(), DataType.DATE) // 添加DATE类型的列
              .addColumn(getColumnName10(), DataType.TIME) // 添加TIME类型的列
              .addColumn(getColumnName11(), DataType.TIMESTAMPTZ) // 添加TIMESTAMPTZ类型的列
              .addPartitionKey(getColumnName1()) // 添加分区键
              .addClusteringKey(getColumnName2(), Scan.Ordering.Order.ASC); // 添加升序聚类键
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        currentTableMetadataBuilder.addColumn(getColumnName12(), DataType.TIMESTAMP); // 添加TIMESTAMP类型的列
      }
      TableMetadata currentTableMetadata = currentTableMetadataBuilder.build(); // 构建表元数据
      admin.createTable(namespace1, getTable4(), currentTableMetadata, options); // 创建表
      PutBuilder.Buildable put = // 创建Put操作构建器
          Put.newBuilder()
              .namespace(namespace1) // 设置命名空间
              .table(getTable4()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), 1)) // 设置分区键
              .clusteringKey(Key.ofInt(getColumnName2(), 2)) // 设置聚类键
              .intValue(getColumnName3(), 1) // 设置INT类型的值
              .bigIntValue(getColumnName4(), 2L) // 设置BIGINT类型的值
              .floatValue(getColumnName5(), 3.0f) // 设置FLOAT类型的值
              .doubleValue(getColumnName6(), 4.0d) // 设置DOUBLE类型的值
              .textValue(getColumnName7(), "5") // 设置TEXT类型的值
              .blobValue(getColumnName8(), "6".getBytes(StandardCharsets.UTF_8)) // 设置BLOB类型的值
              .dateValue(getColumnName9(), LocalDate.now(ZoneId.of("UTC"))) // 设置DATE类型的值
              .timeValue(getColumnName10(), LocalTime.now(ZoneId.of("UTC"))) // 设置TIME类型的值
              .timestampTZValue(getColumnName11(), Instant.now()); // 设置TIMESTAMPTZ类型的值
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        put.timestampValue(getColumnName12(), LocalDateTime.now(ZoneOffset.UTC)); // 设置TIMESTAMP类型的值
      }
      storage.put(put.build()); // 执行Put操作

      // Act // 执行测试操作
      admin.alterColumnType(namespace1, getTable4(), getColumnName3(), DataType.TEXT); // 将第三个列的类型转换为TEXT
      admin.alterColumnType(namespace1, getTable4(), getColumnName4(), DataType.TEXT); // 将第四个列的类型转换为TEXT
      admin.alterColumnType(namespace1, getTable4(), getColumnName5(), DataType.TEXT); // 将第五个列的类型转换为TEXT
      admin.alterColumnType(namespace1, getTable4(), getColumnName6(), DataType.TEXT); // 将第六个列的类型转换为TEXT
      admin.alterColumnType(namespace1, getTable4(), getColumnName7(), DataType.TEXT); // 将第七个列的类型转换为TEXT
      admin.alterColumnType(namespace1, getTable4(), getColumnName8(), DataType.TEXT); // 将第八个列的类型转换为TEXT
      admin.alterColumnType(namespace1, getTable4(), getColumnName9(), DataType.TEXT); // 将第九个列的类型转换为TEXT
      admin.alterColumnType(namespace1, getTable4(), getColumnName10(), DataType.TEXT); // 将第十个列的类型转换为TEXT
      admin.alterColumnType(namespace1, getTable4(), getColumnName11(), DataType.TEXT); // 将第十一个列的类型转换为TEXT
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        admin.alterColumnType(namespace1, getTable4(), getColumnName12(), DataType.TEXT); // 将第十二个列的类型转换为TEXT
      }

      // Assert // 验证测试结果
      TableMetadata.Builder expectedTableMetadataBuilder = // 创建预期的表元数据构建器
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName2(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName3(), DataType.TEXT) // 添加TEXT类型的列
              .addColumn(getColumnName4(), DataType.TEXT) // 添加TEXT类型的列
              .addColumn(getColumnName5(), DataType.TEXT) // 添加TEXT类型的列
              .addColumn(getColumnName6(), DataType.TEXT) // 添加TEXT类型的列
              .addColumn(getColumnName7(), DataType.TEXT) // 添加TEXT类型的列
              .addColumn(getColumnName8(), DataType.TEXT) // 添加TEXT类型的列
              .addColumn(getColumnName9(), DataType.TEXT) // 添加TEXT类型的列
              .addColumn(getColumnName10(), DataType.TEXT) // 添加TEXT类型的列
              .addColumn(getColumnName11(), DataType.TEXT) // 添加TEXT类型的列
              .addPartitionKey(getColumnName1()) // 添加分区键
              .addClusteringKey(getColumnName2(), Scan.Ordering.Order.ASC); // 添加升序聚类键
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        expectedTableMetadataBuilder.addColumn(getColumnName12(), DataType.TEXT); // 添加TEXT类型的列
      }
      TableMetadata expectedTableMetadata = expectedTableMetadataBuilder.build(); // 构建表元数据
      assertThat(admin.getTableMetadata(namespace1, getTable4())).isEqualTo(expectedTableMetadata); // 断言表元数据与预期相等
    } finally {
      admin.dropTable(namespace1, getTable4(), true); // 清理测试数据,删除表
    }
  }

  @Test // 测试方法注解
  public void alterColumnType_WideningConversion_ShouldAlterColumnTypesCorrectly() // 测试列类型的扩大转换(如INT到BIGINT,FLOAT到DOUBLE),验证类型转换成功并保留数据
      throws ExecutionException, IOException {
    try (DistributedStorage storage = storageFactory.getStorage()) { // 使用try-with-resources自动关闭存储实例
      // Arrange // 准备测试数据
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata.Builder currentTableMetadataBuilder = // 创建当前表元数据构建器
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName2(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName3(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName4(), DataType.FLOAT) // 添加FLOAT类型的列
              .addPartitionKey(getColumnName1()) // 添加分区键
              .addClusteringKey(getColumnName2(), Scan.Ordering.Order.ASC); // 添加升序聚类键
      TableMetadata currentTableMetadata = currentTableMetadataBuilder.build(); // 构建表元数据
      admin.createTable(namespace1, getTable4(), currentTableMetadata, options); // 创建表
      int expectedColumn3Value = 1; // 预期的第三个列的值
      float expectedColumn4Value = 4.0f; // 预期的第四个列的值

      PutBuilder.Buildable put = // 创建Put操作构建器
          Put.newBuilder()
              .namespace(namespace1) // 设置命名空间
              .table(getTable4()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), 1)) // 设置分区键
              .clusteringKey(Key.ofInt(getColumnName2(), 2)) // 设置聚类键
              .intValue(getColumnName3(), expectedColumn3Value) // 设置INT类型的值
              .floatValue(getColumnName4(), expectedColumn4Value); // 设置FLOAT类型的值
      storage.put(put.build()); // 执行Put操作

      // Act // 执行测试操作
      admin.alterColumnType(namespace1, getTable4(), getColumnName3(), DataType.BIGINT); // 将第三个列的类型转换为BIGINT
      admin.alterColumnType(namespace1, getTable4(), getColumnName4(), DataType.DOUBLE); // 将第四个列的类型转换为DOUBLE

      // Wait for cache expiry // 等待缓存过期
      Uninterruptibles.sleepUninterruptibly(1, TimeUnit.SECONDS); // 休眠1秒

      // Assert // 验证测试结果
      TableMetadata.Builder expectedTableMetadataBuilder = // 创建预期的表元数据构建器
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName2(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName3(), DataType.BIGINT) // 添加BIGINT类型的列
              .addColumn(getColumnName4(), DataType.DOUBLE) // 添加DOUBLE类型的列
              .addPartitionKey(getColumnName1()) // 添加分区键
              .addClusteringKey(getColumnName2(), Scan.Ordering.Order.ASC); // 添加升序聚类键
      TableMetadata expectedTableMetadata = expectedTableMetadataBuilder.build(); // 构建表元数据
      assertThat(admin.getTableMetadata(namespace1, getTable4())).isEqualTo(expectedTableMetadata); // 断言表元数据与预期相等
      Scan scan = // 创建Scan操作
          Scan.newBuilder()
              .namespace(namespace1) // 设置命名空间
              .table(getTable4()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), 1)) // 设置分区键
              .build(); // 构建Scan操作
      try (Scanner scanner = storage.scan(scan)) { // 使用try-with-resources自动关闭扫描器
        List<Result> results = scanner.all(); // 获取所有扫描结果
        assertThat(results).hasSize(1); // 断言结果数量为1
        Result result = results.get(0); // 获取第一个结果
        assertThat(result.getBigInt(getColumnName3())).isEqualTo(expectedColumn3Value); // 断言第三个列的BIGINT值与预期相等
        assertThat(result.getDouble(getColumnName4())).isEqualTo(expectedColumn4Value); // 断言第四个列的DOUBLE值与预期相等
      }
    } finally {
      admin.dropTable(namespace1, getTable4(), true); // 清理测试数据,删除表
    }
  }

  @Test // 测试方法注解
  public void getNamespaceNames_ShouldReturnCreatedNamespaces() throws ExecutionException { // 测试获取所有命名空间名称,验证返回正确的命名空间列表
    // Arrange // 准备测试数据

    // Act // 执行测试操作
    Set<String> namespaces = admin.getNamespaceNames(); // 获取所有命名空间名称

    // Assert // 验证测试结果
    assertThat(namespaces).containsOnly(namespace1, namespace2, systemNamespaceName); // 断言命名空间集合只包含预期的命名空间
  }

  @Test // 测试方法注解
  public void addNewColumnToTable_ForNonExistingTable_ShouldThrowIllegalArgumentException() { // 测试为不存在的表添加列,验证抛出异常
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证异常
    assertThatThrownBy(
            () ->
                admin.addNewColumnToTable(namespace1, getTable4(), getColumnName2(), DataType.TEXT)) // 断言添加列抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
  }

  @Test // 测试方法注解
  public void addNewColumnToTable_ForAlreadyExistingColumn_ShouldThrowIllegalArgumentException() { // 测试为已存在的列添加列,验证抛出异常
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证异常
    assertThatThrownBy(
            () ->
                admin.addNewColumnToTable(namespace1, getTable1(), getColumnName2(), DataType.TEXT)) // 断言添加列抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
  }

  @Test // 测试方法注解
  public void
      addNewColumnToTable_IfNotExists_ForAlreadyExistingColumn_ShouldNotThrowAnyException() { // 测试使用ifNotExists参数为已存在的列添加列,验证不抛出异常
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证不抛出异常
    assertThatCode(
            () ->
                admin.addNewColumnToTable(
                    namespace1, getTable1(), getColumnName7(), DataType.TEXT, false, true)) // 断言添加列不抛出异常
        .doesNotThrowAnyException(); // 不抛出任何异常
  }

  @Test // 测试方法注解
  public void dropColumnFromTable_ForNonExistingTable_ShouldThrowIllegalArgumentException() { // 测试从不存在的表删除列,验证抛出异常
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证异常
    assertThatThrownBy(() -> admin.dropColumnFromTable(namespace1, getTable4(), getColumnName2())) // 断言删除列抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
  }

  @Test // 测试方法注解
  public void dropColumnFromTable_ForNonExistingColumn_ShouldThrowIllegalArgumentException() { // 测试删除不存在的列,验证抛出异常
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证异常
    assertThatThrownBy(
            () -> admin.dropColumnFromTable(namespace1, getTable1(), "nonExistingColumn")) // 断言删除列抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
  }

  @Test // 测试方法注解
  public void dropColumnFromTable_ForPrimaryKeyColumn_ShouldThrowIllegalArgumentException() { // 测试删除主键列,验证抛出异常
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证异常
    assertThatThrownBy(() -> admin.dropColumnFromTable(namespace1, getTable1(), getColumnName1())) // 断言删除第一个列抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
    assertThatThrownBy(() -> admin.dropColumnFromTable(namespace1, getTable1(), getColumnName3())) // 断言删除第三个列抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
  }

  @Test // 测试方法注解
  public void dropColumnFromTable_ForIndexedColumn_ShouldDropColumnAndIndexCorrectly() // 测试删除索引列,验证列和索引都被正确删除
      throws ExecutionException {
    try {
      // Arrange // 准备测试数据
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata currentTableMetadata = // 创建当前表元数据
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName2(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName3(), DataType.TEXT) // 添加TEXT类型的列
              .addPartitionKey(getColumnName1()) // 添加分区键
              .addSecondaryIndex(getColumnName2()) // 添加二级索引
              .build(); // 构建表元数据
      admin.createTable(namespace1, getTable4(), currentTableMetadata, options); // 创建表

      // Act // 执行测试操作
      admin.dropColumnFromTable(namespace1, getTable4(), getColumnName2()); // 删除第二个列

      // Assert // 验证测试结果
      TableMetadata expectedTableMetadata = // 创建预期的表元数据
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName3(), DataType.TEXT) // 添加TEXT类型的列
              .addPartitionKey(getColumnName1()) // 添加分区键
              .build(); // 构建表元数据
      assertThat(admin.getTableMetadata(namespace1, getTable4())).isEqualTo(expectedTableMetadata); // 断言表元数据与预期相等
      assertThat(admin.indexExists(namespace1, getTable4(), getColumnName2())).isFalse(); // 断言第二个列的索引不存在
    } finally {
      admin.dropTable(namespace1, getTable4(), true); // 清理测试数据,删除表
    }
  }

  @Test // 测试方法注解
  public void dropColumnFromTable_IfExists_ForNonExistingColumn_ShouldNotThrowAnyException() { // 测试使用ifExists参数删除不存在的列,验证不抛出异常
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证不抛出异常
    assertThatCode(
            () -> admin.dropColumnFromTable(namespace1, getTable1(), "nonExistingColumn", true)) // 断言删除列不抛出异常
        .doesNotThrowAnyException(); // 不抛出任何异常
  }

  @Test // 测试方法注解
  public void renameColumn_ForNonExistingTable_ShouldThrowIllegalArgumentException() { // 测试重命名不存在的表的列,验证抛出异常
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证异常
    assertThatThrownBy(
            () -> admin.renameColumn(namespace1, getTable4(), getColumnName2(), getColumnName3())) // 断言重命名列抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
  }

  @Test // 测试方法注解
  public void renameColumn_ForNonExistingColumn_ShouldThrowIllegalArgumentException() { // 测试重命名不存在的列,验证抛出异常
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证异常
    assertThatThrownBy(
            () ->
                admin.renameColumn(namespace1, getTable1(), "nonExistingColumn", getColumnName3())) // 断言重命名列抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
  }

  @Test // 测试方法注解
  public void renameColumn_ForPrimaryKeyColumn_ShouldRenameColumnCorrectly() // 测试重命名主键列,验证列重命名成功
      throws ExecutionException {
    try {
      // Arrange // 准备测试数据
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata currentTableMetadata = // 创建当前表元数据
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName2(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName3(), DataType.TEXT) // 添加TEXT类型的列
              .addColumn(getColumnName4(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName5(), DataType.INT) // 添加INT类型的列
              .addPartitionKey(getColumnName1()) // 添加分区键
              .addPartitionKey(getColumnName2()) // 添加分区键
              .addClusteringKey(getColumnName3()) // 添加聚类键
              .addClusteringKey(getColumnName4()) // 添加聚类键
              .build(); // 构建表元数据
      admin.createTable(namespace1, getTable4(), currentTableMetadata, options); // 创建表

      // Act // 执行测试操作
      admin.renameColumn(namespace1, getTable4(), getColumnName1(), getColumnName6()); // 重命名第一个列为第六个列
      admin.renameColumn(namespace1, getTable4(), getColumnName3(), getColumnName7()); // 重命名第三个列为第七个列

      // Assert // 验证测试结果
      TableMetadata expectedTableMetadata = // 创建预期的表元数据
          TableMetadata.newBuilder()
              .addColumn(getColumnName6(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName2(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName7(), DataType.TEXT) // 添加TEXT类型的列
              .addColumn(getColumnName4(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName5(), DataType.INT) // 添加INT类型的列
              .addPartitionKey(getColumnName6()) // 添加分区键
              .addPartitionKey(getColumnName2()) // 添加分区键
              .addClusteringKey(getColumnName7()) // 添加聚类键
              .addClusteringKey(getColumnName4()) // 添加聚类键
              .build(); // 构建表元数据
      assertThat(admin.getTableMetadata(namespace1, getTable4())).isEqualTo(expectedTableMetadata); // 断言表元数据与预期相等
    } finally {
      admin.dropTable(namespace1, getTable4(), true); // 清理测试数据,删除表
    }
  }

  @Test // 测试方法注解
  public void renameColumn_ForIndexKeyColumn_ShouldRenameColumnAndIndexCorrectly() // 测试重命名索引列,验证列和索引都被正确重命名
      throws ExecutionException {
    try {
      // Arrange // 准备测试数据
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata currentTableMetadata = // 创建当前表元数据
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName2(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName3(), DataType.TEXT) // 添加TEXT类型的列
              .addPartitionKey(getColumnName1()) // 添加分区键
              .addClusteringKey(getColumnName2()) // 添加聚类键
              .addSecondaryIndex(getColumnName1()) // 添加二级索引
              .addSecondaryIndex(getColumnName3()) // 添加二级索引
              .build(); // 构建表元数据
      admin.createTable(namespace1, getTable4(), currentTableMetadata, options); // 创建表

      // Act // 执行测试操作
      admin.renameColumn(namespace1, getTable4(), getColumnName1(), getColumnName5()); // 重命名第一个列为第五个列
      admin.renameColumn(namespace1, getTable4(), getColumnName3(), getColumnName4()); // 重命名第三个列为第四个列

      // Assert // 验证测试结果
      TableMetadata expectedTableMetadata = // 创建预期的表元数据
          TableMetadata.newBuilder()
              .addColumn(getColumnName5(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName2(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName4(), DataType.TEXT) // 添加TEXT类型的列
              .addPartitionKey(getColumnName5()) // 添加分区键
              .addClusteringKey(getColumnName2()) // 添加聚类键
              .addSecondaryIndex(getColumnName4()) // 添加二级索引
              .addSecondaryIndex(getColumnName5()) // 添加二级索引
              .build(); // 构建表元数据
      assertThat(admin.getTableMetadata(namespace1, getTable4())).isEqualTo(expectedTableMetadata); // 断言表元数据与预期相等
      assertThat(admin.indexExists(namespace1, getTable4(), getColumnName1())).isFalse(); // 断言第一个列的索引不存在
      assertThat(admin.indexExists(namespace1, getTable4(), getColumnName5())).isTrue(); // 断言第五个列的索引存在
      assertThat(admin.indexExists(namespace1, getTable4(), getColumnName3())).isFalse(); // 断言第三个列的索引不存在
      assertThat(admin.indexExists(namespace1, getTable4(), getColumnName4())).isTrue(); // 断言第四个列的索引存在
    } finally {
      admin.dropTable(namespace1, getTable4(), true); // 清理测试数据,删除表
    }
  }

  @Test // 测试方法注解
  public void renameTable_ForNonExistingTable_ShouldThrowIllegalArgumentException() { // 测试重命名不存在的表,验证抛出异常
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证异常
    assertThatThrownBy(() -> admin.renameTable(namespace1, getTable4(), "newTableName")) // 断言重命名表抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
  }

  @Test // 测试方法注解
  public void renameTable_IfNewTableNameAlreadyExists_ShouldThrowIllegalArgumentException() // 测试重命名表到已存在的表名,验证抛出异常
      throws ExecutionException {
    String newTableName = "new" + getTable4(); // 新表名
    try {
      // Arrange // 准备测试数据
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata tableMetadata = // 创建表元数据
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName2(), DataType.INT) // 添加INT类型的列
              .addPartitionKey(getColumnName1()) // 添加分区键
              .build(); // 构建表元数据
      admin.createTable(namespace1, getTable4(), tableMetadata, options); // 创建表
      admin.createTable(namespace1, newTableName, tableMetadata, options); // 创建新表

      // Act Assert // 执行测试操作并验证异常
      assertThatThrownBy(() -> admin.renameTable(namespace1, getTable4(), newTableName)) // 断言重命名表抛出异常
          .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
    } finally {
      admin.dropTable(namespace1, getTable4(), true); // 清理测试数据,删除旧表
      admin.dropTable(namespace1, newTableName, true); // 清理测试数据,删除新表
    }
  }

  @Test // 测试方法注解
  public void renameTable_ForExistingTableWithIndexes_ShouldRenameTableAndIndexesCorrectly() // 测试重命名带索引的表,验证表和索引都被正确重命名
      throws ExecutionException {
    String newTableName = "new" + getTable4(); // 新表名
    try {
      // Arrange // 准备测试数据
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata tableMetadata = // 创建表元数据
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName2(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName3(), DataType.INT) // 添加INT类型的列
              .addPartitionKey(getColumnName1()) // 添加分区键
              .addSecondaryIndex(getColumnName2()) // 添加二级索引
              .addSecondaryIndex(getColumnName3()) // 添加二级索引
              .build(); // 构建表元数据
      admin.createTable(namespace1, getTable4(), tableMetadata, options); // 创建表

      // Act // 执行测试操作
      admin.renameTable(namespace1, getTable4(), newTableName); // 重命名表

      // Assert // 验证测试结果
      assertThat(admin.tableExists(namespace1, getTable4())).isFalse(); // 断言旧表名不存在
      assertThat(admin.tableExists(namespace1, newTableName)).isTrue(); // 断言新表名存在
      assertThat(admin.getTableMetadata(namespace1, newTableName)).isEqualTo(tableMetadata); // 断言新表的元数据与预期相等
      assertThat(admin.indexExists(namespace1, getTable4(), getColumnName2())).isFalse(); // 断言旧表的第二个列索引不存在
      assertThat(admin.indexExists(namespace1, getTable4(), getColumnName3())).isFalse(); // 断言旧表的第三个列索引不存在
      assertThat(admin.indexExists(namespace1, newTableName, getColumnName2())).isTrue(); // 断言新表的第二个列索引存在
      assertThat(admin.indexExists(namespace1, newTableName, getColumnName3())).isTrue(); // 断言新表的第三个列索引存在
      assertThatCode(() -> admin.dropIndex(namespace1, newTableName, getColumnName2())) // 断言删除新表的第二个列索引不抛出异常
          .doesNotThrowAnyException(); // 不抛出任何异常
      assertThatCode(() -> admin.dropIndex(namespace1, newTableName, getColumnName3())) // 断言删除新表的第三个列索引不抛出异常
          .doesNotThrowAnyException(); // 不抛出任何异常
    } finally {
      admin.dropTable(namespace1, getTable4(), true); // 清理测试数据,删除旧表
      admin.dropTable(namespace1, newTableName, true); // 清理测试数据,删除新表
    }
  }

  @Test // 测试方法注解
  public void renameTable_IfOnlyOneTableExists_ShouldRenameTableCorrectly() // 测试重命名命名空间中唯一的表,验证表重命名成功
      throws ExecutionException {
    String newTableName = "new" + getTable4(); // 新表名
    try {
      // Arrange // 准备测试数据
      admin.createNamespace(namespace3); // 创建命名空间
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata tableMetadata = // 创建表元数据
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName2(), DataType.INT) // 添加INT类型的列
              .addPartitionKey(getColumnName1()) // 添加分区键
              .build(); // 构建表元数据
      admin.createTable(namespace3, getTable4(), tableMetadata, options); // 创建表

      // Act // 执行测试操作
      admin.renameTable(namespace3, getTable4(), newTableName); // 重命名表

      // Assert // 验证测试结果
      assertThat(admin.tableExists(namespace3, getTable4())).isFalse(); // 断言旧表名不存在
      assertThat(admin.tableExists(namespace3, newTableName)).isTrue(); // 断言新表名存在
      assertThat(admin.getTableMetadata(namespace3, newTableName)).isEqualTo(tableMetadata); // 断言新表的元数据与预期相等
    } finally {
      admin.dropTable(namespace3, getTable4(), true); // 清理测试数据,删除旧表
      admin.dropTable(namespace3, newTableName, true); // 清理测试数据,删除新表
      admin.dropNamespace(namespace3, true); // 清理测试数据,删除命名空间
    }
  }

  @Test // 测试方法注解
  public void alterColumnType_ForNonExistingTable_ShouldThrowIllegalArgumentException() { // 测试修改不存在表的列类型,验证抛出异常
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证异常
    assertThatThrownBy(
            () ->
                admin.alterColumnType(
                    namespace1, "nonExistingTable", getColumnName2(), DataType.TEXT)) // 断言修改列类型抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
  }

  @Test // 测试方法注解
  public void alterColumnType_ForNonExistingColumn_ShouldThrowIllegalArgumentException() { // 测试修改不存在列的类型,验证抛出异常
    // Arrange // 准备测试数据

    // Act Assert // 执行测试操作并验证异常
    assertThatThrownBy(
            () ->
                admin.alterColumnType(namespace1, getTable1(), "nonExistingColumn", DataType.TEXT)) // 断言修改列类型抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
  }

  @Test // 测试方法注解
  public void alterColumnType_ForPrimaryKeyOrIndexKeyColumn_ShouldThrowIllegalArgumentException() // 测试修改主键或索引键列的类型,验证抛出异常
      throws ExecutionException {
    try {
      // Arrange // 准备测试数据
      Map<String, String> options = getCreationOptions(); // 获取创建选项
      TableMetadata currentTableMetadata = // 创建当前表元数据
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName2(), DataType.INT) // 添加INT类型的列
              .addColumn(getColumnName3(), DataType.INT) // 添加INT类型的列
              .addPartitionKey(getColumnName1()) // 添加分区键
              .addClusteringKey(getColumnName2()) // 添加聚类键
              .addSecondaryIndex(getColumnName3()) // 添加二级索引
              .build(); // 构建表元数据
      admin.createTable(namespace1, getTable4(), currentTableMetadata, options); // 创建表

      // Act Assert // 执行测试操作并验证异常
      assertThatThrownBy(
              () -> admin.alterColumnType(namespace1, getTable4(), getColumnName1(), DataType.TEXT)) // 断言修改第一个列类型抛出异常
          .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
      assertThatThrownBy(
              () -> admin.alterColumnType(namespace1, getTable4(), getColumnName2(), DataType.TEXT)) // 断言修改第二个列类型抛出异常
          .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
      assertThatThrownBy(
              () -> admin.alterColumnType(namespace1, getTable4(), getColumnName3(), DataType.TEXT)) // 断言修改第三个列类型抛出异常
          .isInstanceOf(IllegalArgumentException.class); // 异常类型为IllegalArgumentException
    } finally {
      admin.dropTable(namespace1, getTable4(), true); // 清理测试数据,删除表
    }
  }

  @Test // 测试方法注解
  public void
      upgrade_WhenMetadataTableExistsButNotNamespacesTable_ShouldCreateNamespacesTableAndImportExistingNamespaces() // 测试升级功能,当元数据表存在但命名空间表不存在时,验证创建命名空间表并导入现有命名空间
          throws Exception {
    AdminTestUtils adminTestUtils = getAdminTestUtils(getTestName()); // 获取管理员测试工具
    try {
      // Arrange // 准备测试数据
      adminTestUtils.dropNamespacesTable(); // 删除命名空间表

      // Act // 执行测试操作
      admin.upgrade(getCreationOptions()); // 执行升级操作

      // Assert // 验证测试结果
      assertThat(admin.getNamespaceNames()) // 断言命名空间名称集合
          .containsOnly(namespace1, namespace2, systemNamespaceName); // 只包含预期的命名空间
    } finally {
      adminTestUtils.close(); // 关闭管理员测试工具
    }
  }

  protected boolean isIndexOnBooleanColumnSupported() { // 检查是否支持在BOOLEAN列上创建索引,由子类重写
    return true; // 默认返回true,表示支持
  }

  protected boolean isIndexOnBlobColumnSupported() { // 检查是否支持在BLOB列上创建索引,由子类重写
    return true; // 默认返回true,表示支持
  }

  protected boolean isTimestampTypeSupported() { // 检查是否支持TIMESTAMP类型,由子类重写
    return true; // 默认返回true,表示支持
  }

  protected boolean isCreateIndexOnTextColumnEnabled() { // 检查是否允许在TEXT列上创建索引,由子类重写
    return true; // 默认返回true,表示允许
  }
}