package com.scalar.db.transaction.jdbc; // JDBC事务管理器的测试包，包含基于JDBC的事务管理相关测试类

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于断言测试结果
import static org.assertj.core.api.Assertions.assertThatCode; // 导入AssertJ的代码断言方法，用于验证代码执行是否抛出异常
import static org.mockito.ArgumentMatchers.any; // 导入Mockito的参数匹配器，用于匹配任意参数
import static org.mockito.Mockito.verify; // 导入Mockito的验证方法，用于验证mock对象的方法调用
import static org.mockito.Mockito.when; // 导入Mockito的when方法，用于设置mock对象的行为

import com.google.common.collect.ImmutableMap; // 导入Google Guava的不可变Map类，用于创建不可修改的映射
import com.google.common.collect.ImmutableSet; // 导入Google Guava的不可变Set类，用于创建不可修改的集合
import com.scalar.db.api.TableMetadata; // 导入ScalarDB的表元数据接口，描述表的结构信息
import com.scalar.db.exception.storage.ExecutionException; // 导入ScalarDB的存储执行异常类，表示存储操作失败
import com.scalar.db.io.DataType; // 导入ScalarDB的数据类型枚举，定义支持的数据类型
import com.scalar.db.storage.jdbc.JdbcAdmin; // 导入JDBC存储的管理类，负责JDBC数据库的元数据管理操作
import java.util.Collections; // 导入Java集合工具类，提供不可修改的空集合
import java.util.Map; // 导入Java Map接口，表示键值对映射
import java.util.Set; // 导入Java Set接口，表示不重复元素的集合
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记在每个测试方法前执行的方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于创建mock对象
import org.mockito.MockitoAnnotations; // 导入Mockito的注解初始化类，用于初始化mock注解

public class JdbcTransactionAdminTest { // JDBC事务管理器的单元测试类，验证JdbcTransactionAdmin类的所有管理操作是否正确委托给底层的JdbcAdmin

  @Mock private JdbcAdmin jdbcAdmin; // 使用Mockito创建的JdbcAdmin模拟对象，用于模拟底层JDBC存储的管理操作
  private JdbcTransactionAdmin admin; // 被测试的JDBC事务管理器实例，负责协调JDBC存储的元数据操作

  @BeforeEach // JUnit5注解，标记在每个测试方法执行前运行的初始化方法
  public void setUp() throws Exception { // 测试初始化方法，在每个测试前准备测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解，自动创建并注入所有@Mock标注的模拟对象
    admin = new JdbcTransactionAdmin(jdbcAdmin); // 创建JdbcTransactionAdmin实例，传入模拟的JdbcAdmin对象进行测试
  } // setUp方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void createNamespace_ShouldCallJdbcAdminProperly() throws ExecutionException { // 测试创建命名空间操作是否正确委托给JdbcAdmin
    // Arrange // 测试准备阶段，设置测试所需的前置条件

    // Act // 测试执行阶段，调用被测试的方法
    admin.createNamespace("ns", Collections.emptyMap()); // 调用被测试的createNamespace方法，传入命名空间名称和空配置选项

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(jdbcAdmin).createNamespace("ns", Collections.emptyMap()); // 验证JdbcAdmin的createNamespace方法被正确调用，参数匹配
  } // createNamespace_ShouldCallJdbcAdminProperly测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void createTable_ShouldCallJdbcAdminProperly() throws ExecutionException { // 测试创建表操作是否正确委托给JdbcAdmin
    // Arrange // 测试准备阶段，创建测试所需的表元数据对象
    TableMetadata metadata = // 构建表元数据对象，定义表的结构
        TableMetadata.newBuilder().addColumn("c1", DataType.INT).addPartitionKey("c1").build(); // 创建包含一个INT类型列c1的表元数据，c1作为分区键

    // Act // 测试执行阶段，调用被测试的方法
    admin.createTable("ns", "tbl", metadata, Collections.emptyMap()); // 调用被测试的createTable方法，传入命名空间、表名、元数据和空配置选项

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(jdbcAdmin).createTable("ns", "tbl", metadata, Collections.emptyMap()); // 验证JdbcAdmin的createTable方法被正确调用，所有参数匹配
  } // createTable_ShouldCallJdbcAdminProperly测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void dropTable_ShouldCallJdbcAdminProperly() throws ExecutionException { // 测试删除表操作是否正确委托给JdbcAdmin
    // Arrange // 测试准备阶段，本测试无需额外准备

    // Act // 测试执行阶段，调用被测试的方法
    admin.dropTable("ns", "tbl"); // 调用被测试的dropTable方法，传入命名空间和表名

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(jdbcAdmin).dropTable("ns", "tbl"); // 验证JdbcAdmin的dropTable方法被正确调用，参数匹配
  } // dropTable_ShouldCallJdbcAdminProperly测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void dropNamespace_ShouldCallJdbcAdminProperly() throws ExecutionException { // 测试删除命名空间操作是否正确委托给JdbcAdmin
    // Arrange // 测试准备阶段，本测试无需额外准备

    // Act // 测试执行阶段，调用被测试的方法
    admin.dropNamespace("ns"); // 调用被测试的dropNamespace方法，传入命名空间名称

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(jdbcAdmin).dropNamespace("ns"); // 验证JdbcAdmin的dropNamespace方法被正确调用，参数匹配
  } // dropNamespace_ShouldCallJdbcAdminProperly测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void truncateTable_ShouldCallJdbcAdminProperly() throws ExecutionException { // 测试清空表操作是否正确委托给JdbcAdmin
    // Arrange // 测试准备阶段，本测试无需额外准备

    // Act // 测试执行阶段，调用被测试的方法
    admin.truncateTable("ns", "tbl"); // 调用被测试的truncateTable方法，传入命名空间和表名

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(jdbcAdmin).truncateTable("ns", "tbl"); // 验证JdbcAdmin的truncateTable方法被正确调用，参数匹配
  } // truncateTable_ShouldCallJdbcAdminProperly测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void createIndex_ShouldCallJdbcAdminProperly() throws ExecutionException { // 测试创建索引操作是否正确委托给JdbcAdmin
    // Arrange // 测试准备阶段，本测试无需额外准备

    // Act // 测试执行阶段，调用被测试的方法
    admin.createIndex("ns", "tbl", "col", Collections.emptyMap()); // 调用被测试的createIndex方法，传入命名空间、表名、列名和空配置选项

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(jdbcAdmin).createIndex("ns", "tbl", "col", Collections.emptyMap()); // 验证JdbcAdmin的createIndex方法被正确调用，所有参数匹配
  } // createIndex_ShouldCallJdbcAdminProperly测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void dropIndex_ShouldCallJdbcAdminProperly() throws ExecutionException { // 测试删除索引操作是否正确委托给JdbcAdmin
    // Arrange // 测试准备阶段，本测试无需额外准备

    // Act // 测试执行阶段，调用被测试的方法
    admin.dropIndex("ns", "tbl", "col"); // 调用被测试的dropIndex方法，传入命名空间、表名和列名

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(jdbcAdmin).dropIndex("ns", "tbl", "col"); // 验证JdbcAdmin的dropIndex方法被正确调用，参数匹配
  } // dropIndex_ShouldCallJdbcAdminProperly测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void getTableMetadata_ShouldCallJdbcAdminProperly() throws ExecutionException { // 测试获取表元数据操作是否正确委托给JdbcAdmin
    // Arrange // 测试准备阶段，创建测试所需的表元数据对象并设置mock行为
    TableMetadata metadata = // 构建表元数据对象，用于测试返回值
        TableMetadata.newBuilder().addColumn("c1", DataType.INT).addPartitionKey("c1").build(); // 创建包含一个INT类型列c1的表元数据，c1作为分区键
    when(jdbcAdmin.getTableMetadata(any(), any())).thenReturn(metadata); // 设置mock行为，当调用JdbcAdmin的getTableMetadata方法时返回预定义的元数据对象

    // Act // 测试执行阶段，调用被测试的方法
    TableMetadata actual = admin.getTableMetadata("ns", "tbl"); // 调用被测试的getTableMetadata方法，传入命名空间和表名，获取实际返回的元数据

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(jdbcAdmin).getTableMetadata("ns", "tbl"); // 验证JdbcAdmin的getTableMetadata方法被正确调用，参数匹配
    assertThat(actual).isEqualTo(metadata); // 断言实际返回的元数据与预期的元数据对象相等
  } // getTableMetadata_ShouldCallJdbcAdminProperly测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void getNamespaceTableNames_ShouldCallJdbcAdminProperly() throws ExecutionException { // 测试获取命名空间下所有表名操作是否正确委托给JdbcAdmin
    // Arrange // 测试准备阶段，创建测试所需的表名集合并设置mock行为
    Set<String> tableNames = ImmutableSet.of("tbl1", "tbl2", "tbl3"); // 创建包含三个表名的不可变集合，用于测试返回值
    when(jdbcAdmin.getNamespaceTableNames(any())).thenReturn(tableNames); // 设置mock行为，当调用JdbcAdmin的getNamespaceTableNames方法时返回预定义的表名集合

    // Act // 测试执行阶段，调用被测试的方法
    Set<String> actual = admin.getNamespaceTableNames("ns"); // 调用被测试的getNamespaceTableNames方法，传入命名空间，获取实际返回的表名集合

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(jdbcAdmin).getNamespaceTableNames("ns"); // 验证JdbcAdmin的getNamespaceTableNames方法被正确调用，参数匹配
    assertThat(actual).isEqualTo(tableNames); // 断言实际返回的表名集合与预期的表名集合相等
  } // getNamespaceTableNames_ShouldCallJdbcAdminProperly测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void namespaceExists_ShouldCallJdbcAdminProperly() throws ExecutionException { // 测试检查命名空间是否存在操作是否正确委托给JdbcAdmin
    // Arrange // 测试准备阶段，设置mock行为
    when(jdbcAdmin.namespaceExists(any())).thenReturn(true); // 设置mock行为，当调用JdbcAdmin的namespaceExists方法时返回true

    // Act // 测试执行阶段，调用被测试的方法
    boolean actual = admin.namespaceExists("ns"); // 调用被测试的namespaceExists方法，传入命名空间，获取实际返回的布尔值

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(jdbcAdmin).namespaceExists("ns"); // 验证JdbcAdmin的namespaceExists方法被正确调用，参数匹配
    assertThat(actual).isTrue(); // 断言实际返回的布尔值为true
  } // namespaceExists_ShouldCallJdbcAdminProperly测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void createCoordinatorTables_ShouldDoNothing() { // 测试创建协调器表操作应该什么也不做，因为JDBC事务不需要协调器表
    // Arrange // 测试准备阶段，本测试无需额外准备

    // Act Assert // 测试执行和断言阶段合并
    assertThatCode(() -> admin.createCoordinatorTables(Collections.emptyMap())) // 使用AssertJ验证执行createCoordinatorTables方法时不会抛出任何异常
        .doesNotThrowAnyException(); // 断言代码执行过程中没有抛出任何异常
  } // createCoordinatorTables_ShouldDoNothing测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void dropCoordinatorTables_ShouldDoNothing() { // 测试删除协调器表操作应该什么也不做，因为JDBC事务不需要协调器表
    // Arrange // 测试准备阶段，本测试无需额外准备

    // Act Assert // 测试执行和断言阶段合并
    assertThatCode(() -> admin.dropCoordinatorTables()).doesNotThrowAnyException(); // 使用AssertJ验证执行dropCoordinatorTables方法时不会抛出任何异常
  } // dropCoordinatorTables_ShouldDoNothing测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void truncateCoordinatorTables_ShouldDoNothing() { // 测试清空调调器表操作应该什么也不做，因为JDBC事务不需要协调器表
    // Arrange // 测试准备阶段，本测试无需额外准备

    // Act Assert // 测试执行和断言阶段合并
    assertThatCode(() -> admin.truncateCoordinatorTables()).doesNotThrowAnyException(); // 使用AssertJ验证执行truncateCoordinatorTables方法时不会抛出任何异常
  } // truncateCoordinatorTables_ShouldDoNothing测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void coordinatorTablesExist_ShouldReturnTrue() { // 测试检查协调器表是否存在操作应该返回true，因为JDBC事务不需要协调器表
    // Arrange // 测试准备阶段，本测试无需额外准备

    // Act // 测试执行阶段，调用被测试的方法
    boolean actual = admin.coordinatorTablesExist(); // 调用被测试的coordinatorTablesExist方法，获取实际返回的布尔值

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    assertThat(actual).isTrue(); // 断言实际返回的布尔值为true
  } // coordinatorTablesExist_ShouldReturnTrue测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void repairTable_ShouldCallJdbcAdminProperly() throws ExecutionException { // 测试修复表操作是否正确委托给JdbcAdmin
    // Arrange // 测试准备阶段，创建测试所需的参数
    String namespace = "ns"; // 定义命名空间名称
    String table = "tbl"; // 定义表名
    TableMetadata metadata = // 构建表元数据对象，定义表的结构
        TableMetadata.newBuilder().addColumn("c1", DataType.INT).addPartitionKey("c1").build(); // 创建包含一个INT类型列c1的表元数据，c1作为分区键
    Map<String, String> options = ImmutableMap.of("foo", "bar"); // 创建包含一个键值对的不可变映射，作为修复选项

    // Act // 测试执行阶段，调用被测试的方法
    admin.repairTable(namespace, table, metadata, options); // 调用被测试的repairTable方法，传入命名空间、表名、元数据和选项

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(jdbcAdmin).repairTable(namespace, table, metadata, options); // 验证JdbcAdmin的repairTable方法被正确调用，所有参数匹配
  } // repairTable_ShouldCallJdbcAdminProperly测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void repairCoordinatorTables_ShouldDoNothing() { // 测试修复协调器表操作应该什么也不做，因为JDBC事务不需要协调器表
    // Arrange // 测试准备阶段，本测试无需额外准备

    // Act // 测试执行阶段，调用被测试的方法
    assertThatCode(() -> admin.repairCoordinatorTables(Collections.emptyMap())) // 使用AssertJ验证执行repairCoordinatorTables方法时不会抛出任何异常
        .doesNotThrowAnyException(); // 断言代码执行过程中没有抛出任何异常
  } // repairCoordinatorTables_ShouldDoNothing测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void addNewColumnToTable_ShouldCallJdbcAdminProperly() throws ExecutionException { // 测试向表添加新列操作是否正确委托给JdbcAdmin
    // Arrange // 测试准备阶段，创建测试所需的参数
    String namespace = "ns"; // 定义命名空间名称
    String table = "tbl"; // 定义表名
    String column = "c1"; // 定义新列名称
    DataType dataType = DataType.TEXT; // 定义新列的数据类型为TEXT

    // Act // 测试执行阶段，调用被测试的方法
    admin.addNewColumnToTable(namespace, table, column, dataType); // 调用被测试的addNewColumnToTable方法，传入命名空间、表名、列名和数据类型

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(jdbcAdmin).addNewColumnToTable(namespace, table, column, dataType); // 验证JdbcAdmin的addNewColumnToTable方法被正确调用，所有参数匹配
  } // addNewColumnToTable_ShouldCallJdbcAdminProperly测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void dropColumnFromTable_ShouldCallJdbcAdminProperly() throws ExecutionException { // 测试从表删除列操作是否正确委托给JdbcAdmin
    // Arrange // 测试准备阶段，创建测试所需的参数
    String namespace = "ns"; // 定义命名空间名称
    String table = "tbl"; // 定义表名
    String column = "c1"; // 定义要删除的列名称

    // Act // 测试执行阶段，调用被测试的方法
    admin.dropColumnFromTable(namespace, table, column); // 调用被测试的dropColumnFromTable方法，传入命名空间、表名和列名

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(jdbcAdmin).dropColumnFromTable(namespace, table, column); // 验证JdbcAdmin的dropColumnFromTable方法被正确调用，所有参数匹配
  } // dropColumnFromTable_ShouldCallJdbcAdminProperly测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void renameColumn_ShouldCallJdbcAdminProperly() throws ExecutionException { // 测试重命名列操作是否正确委托给JdbcAdmin
    // Arrange // 测试准备阶段，创建测试所需的参数
    String namespace = "ns"; // 定义命名空间名称
    String table = "tbl"; // 定义表名
    String columnName1 = "c1"; // 定义原列名称
    String columnName2 = "c2"; // 定义新列名称

    // Act // 测试执行阶段，调用被测试的方法
    admin.renameColumn(namespace, table, columnName1, columnName2); // 调用被测试的renameColumn方法，传入命名空间、表名、原列名和新列名

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(jdbcAdmin).renameColumn(namespace, table, columnName1, columnName2); // 验证JdbcAdmin的renameColumn方法被正确调用，所有参数匹配
  } // renameColumn_ShouldCallJdbcAdminProperly测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void alterColumnType_ShouldCallJdbcAdminProperly() throws ExecutionException { // 测试修改列数据类型操作是否正确委托给JdbcAdmin
    // Arrange // 测试准备阶段，创建测试所需的参数
    String namespace = "ns"; // 定义命名空间名称
    String table = "tbl"; // 定义表名
    String columnName = "col"; // 定义列名称
    DataType columnType = DataType.BIGINT; // 定义新的列数据类型为BIGINT

    // Act // 测试执行阶段，调用被测试的方法
    admin.alterColumnType(namespace, table, columnName, columnType); // 调用被测试的alterColumnType方法，传入命名空间、表名、列名和新数据类型

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(jdbcAdmin).alterColumnType(namespace, table, columnName, columnType); // 验证JdbcAdmin的alterColumnType方法被正确调用，所有参数匹配
  } // alterColumnType_ShouldCallJdbcAdminProperly测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void renameTable_ShouldCallJdbcAdminProperly() throws ExecutionException { // 测试重命名表操作是否正确委托给JdbcAdmin
    // Arrange // 测试准备阶段，创建测试所需的参数
    String namespace = "ns"; // 定义命名空间名称
    String tableName1 = "tbl1"; // 定义原表名称
    String tableName2 = "tbl2"; // 定义新表名称

    // Act // 测试执行阶段，调用被测试的方法
    admin.renameTable(namespace, tableName1, tableName2); // 调用被测试的renameTable方法，传入命名空间、原表名和新表名

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(jdbcAdmin).renameTable(namespace, tableName1, tableName2); // 验证JdbcAdmin的renameTable方法被正确调用，所有参数匹配
  } // renameTable_ShouldCallJdbcAdminProperly测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void importTable_ShouldCallJdbcAdminProperly() throws ExecutionException { // 测试导入表操作是否正确委托给JdbcAdmin
    // Arrange // 测试准备阶段，创建测试所需的参数
    String namespace = "ns"; // 定义命名空间名称
    String table = "tbl"; // 定义表名

    // Act // 测试执行阶段，调用被测试的方法
    admin.importTable(namespace, table, Collections.emptyMap(), Collections.emptyMap()); // 调用被测试的importTable方法，传入命名空间、表名和两个空配置映射

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(jdbcAdmin).importTable(namespace, table, Collections.emptyMap(), Collections.emptyMap()); // 验证JdbcAdmin的importTable方法被正确调用，所有参数匹配
  } // importTable_ShouldCallJdbcAdminProperly测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void getNamespaceNames_ShouldCallJdbcAdminProperly() throws ExecutionException { // 测试获取所有命名空间名称操作是否正确委托给JdbcAdmin
    // Arrange // 测试准备阶段，创建测试所需的命名空间集合并设置mock行为
    Set<String> namespaceNames = ImmutableSet.of("n1", "n2"); // 创建包含两个命名空间名称的不可变集合，用于测试返回值
    when(jdbcAdmin.getNamespaceNames()).thenReturn(namespaceNames); // 设置mock行为，当调用JdbcAdmin的getNamespaceNames方法时返回预定义的命名空间集合

    // Act // 测试执行阶段，调用被测试的方法
    Set<String> actualNamespaces = admin.getNamespaceNames(); // 调用被测试的getNamespaceNames方法，获取实际返回的命名空间集合

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(jdbcAdmin).getNamespaceNames(); // 验证JdbcAdmin的getNamespaceNames方法被正确调用
    assertThat(actualNamespaces).containsOnly("n1", "n2"); // 断言实际返回的命名空间集合只包含预期的两个命名空间名称
  } // getNamespaceNames_ShouldCallJdbcAdminProperly测试方法结束
} // JdbcTransactionAdminTest类结束