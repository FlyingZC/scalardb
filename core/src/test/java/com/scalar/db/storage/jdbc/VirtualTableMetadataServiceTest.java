package com.scalar.db.storage.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.scalar.db.api.VirtualTableInfo;
import com.scalar.db.api.VirtualTableJoinType;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class VirtualTableMetadataServiceTest { // 虚拟表元数据服务测试类，用于测试VirtualTableMetadataService的所有公共方法，包括表的创建、删除、元数据的增删查等操作

  private static final String METADATA_SCHEMA = "scalardb"; // 元数据存储的schema名称常量，用于存储虚拟表元数据的数据库schema

  @Mock private Connection connection; // 使用Mockito注解创建的JDBC连接对象模拟，用于模拟数据库连接操作

  private RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略接口，用于处理不同数据库的特定语法和特性
  private VirtualTableMetadataService service; // 被测试的虚拟表元数据服务对象，负责管理虚拟表的元数据信息

  @BeforeEach
  public void setUp() { // 测试前置方法，在每个测试方法执行前运行，用于初始化测试环境和创建测试对象
    MockitoAnnotations.openMocks(this); // 初始化Mockito注解，自动创建@Mock注解标记的模拟对象
    rdbEngine = new RdbEngineMysql(); // 创建MySQL数据库引擎策略实例，用于处理MySQL特定的SQL语法
    service = new VirtualTableMetadataService(METADATA_SCHEMA, rdbEngine); // 创建虚拟表元数据服务实例，传入元数据schema名称和数据库引擎策略
  }

  @Test
  public void createVirtualTablesTableIfNotExists_TableDoesNotExist_ShouldCreateTable() // 测试方法：当虚拟表元数据表不存在时，应该成功创建该表
      throws Exception { // 声明可能抛出异常，用于处理SQL执行过程中的异常
    // Arrange
    Statement createStatement = mock(Statement.class); // 创建Statement对象的模拟，用于执行SQL语句
    when(connection.createStatement()).thenReturn(createStatement); // 设置模拟行为：当调用connection.createStatement()时返回模拟的Statement对象

    // Act
    service.createVirtualTablesTableIfNotExists(connection); // 调用被测试方法：创建虚拟表元数据表（如果不存在）

    // Assert
    ArgumentCaptor<String> createCaptor = ArgumentCaptor.forClass(String.class); // 创建参数捕获器，用于捕获传递给execute方法的SQL语句
    verify(createStatement).execute(createCaptor.capture()); // 验证Statement的execute方法被调用，并捕获传入的SQL语句
    assertThat(createCaptor.getValue()) // 断言捕获的SQL语句值
        .isEqualTo( // 期望等于以下CREATE TABLE语句
            "CREATE TABLE IF NOT EXISTS `scalardb`.`virtual_tables`(" // 创建虚拟表元数据表的SQL语句，包含完整表结构定义
                + "`full_table_name` VARCHAR(128), " // 完整表名字段，最大128个字符
                + "`left_source_table_full_table_name` VARCHAR(128), " // 左源表完整表名字段
                + "`right_source_table_full_table_name` VARCHAR(128), " // 右源表完整表名字段
                + "`join_type` VARCHAR(20), " // 连接类型字段，存储INNER、LEFT_OUTER等连接类型
                + "`attributes` LONGTEXT, " // 属性字段，LONGTEXT类型用于存储扩展属性信息
                + "PRIMARY KEY (`full_table_name`))"); // 设置full_table_name为主键
  }

  @Test
  public void createVirtualTablesTableIfNotExists_TableExists_ShouldSuppressDuplicateTableError() // 测试方法：当虚拟表元数据表已存在时，应该抑制重复表错误
      throws Exception { // 声明可能抛出异常
    // Arrange
    Statement createStatement = mock(Statement.class); // 创建Statement对象的模拟
    SQLException duplicateTableException = new SQLException("Table already exists", "42S01", 1050); // 创建模拟的SQL异常，错误码42S01表示表已存在，错误码1050是MySQL的重复表错误
    when(createStatement.execute(anyString())).thenThrow(duplicateTableException); // 设置模拟行为：当执行任何SQL语句时抛出表已存在的异常
    when(connection.createStatement()).thenReturn(createStatement); // 设置模拟行为：返回模拟的Statement对象

    // Act
    service.createVirtualTablesTableIfNotExists(connection); // 调用被测试方法，应该能处理表已存在的异常情况

    // Assert
    ArgumentCaptor<String> createCaptor = ArgumentCaptor.forClass(String.class); // 创建参数捕获器
    verify(createStatement).execute(createCaptor.capture()); // 验证execute方法被调用
    assertThat(createCaptor.getValue()) // 断言捕获的SQL语句
        .isEqualTo( // 期望等于创建表的SQL语句
            "CREATE TABLE IF NOT EXISTS `scalardb`.`virtual_tables`(" // 验证即使抛出异常，也会尝试创建表
                + "`full_table_name` VARCHAR(128), " // 验证表结构定义正确
                + "`left_source_table_full_table_name` VARCHAR(128), " // 验证字段定义完整
                + "`right_source_table_full_table_name` VARCHAR(128), " // 验证字段定义完整
                + "`join_type` VARCHAR(20), " // 验证字段定义完整
                + "`attributes` LONGTEXT, " // 验证字段定义完整
                + "PRIMARY KEY (`full_table_name`))"); // 验证主键定义正确
  }

  @Test
  public void deleteVirtualTablesTableIfEmpty_TableIsEmpty_ShouldDeleteTable() throws Exception { // 测试方法：当虚拟表元数据表为空时，应该删除该表
    // Arrange
    Statement selectStatement = mock(Statement.class); // 创建用于查询的Statement模拟
    Statement dropStatement = mock(Statement.class); // 创建用于删除的Statement模拟
    when(connection.createStatement()).thenReturn(selectStatement, dropStatement); // 设置模拟行为：第一次调用返回selectStatement，第二次返回dropStatement
    ResultSet resultSet = mock(ResultSet.class); // 创建ResultSet模拟
    when(resultSet.next()).thenReturn(false); // 设置模拟行为：next()返回false，表示结果集为空
    when(selectStatement.executeQuery(anyString())).thenReturn(resultSet); // 设置模拟行为：执行查询返回空的结果集

    // Act
    service.deleteVirtualTablesTableIfEmpty(connection); // 调用被测试方法：如果表为空则删除

    // Assert
    ArgumentCaptor<String> selectCaptor = ArgumentCaptor.forClass(String.class); // 创建参数捕获器用于查询语句
    verify(selectStatement).executeQuery(selectCaptor.capture()); // 验证查询方法被调用
    assertThat(selectCaptor.getValue()).isEqualTo("SELECT * FROM `scalardb`.`virtual_tables`"); // 断言查询语句正确，查询所有记录以判断表是否为空

    ArgumentCaptor<String> dropCaptor = ArgumentCaptor.forClass(String.class); // 创建参数捕获器用于删除语句
    verify(dropStatement).execute(dropCaptor.capture()); // 验证删除方法被调用
    assertThat(dropCaptor.getValue()).isEqualTo("DROP TABLE `scalardb`.`virtual_tables`"); // 断言删除语句正确，删除虚拟表元数据表
  }

  @Test
  public void deleteVirtualTablesTableIfEmpty_TableIsNotEmpty_ShouldNotDeleteTable() // 测试方法：当虚拟表元数据表不为空时，不应该删除该表
      throws Exception { // 声明可能抛出异常
    // Arrange
    Statement selectStatement = mock(Statement.class); // 创建用于查询的Statement模拟
    when(connection.createStatement()).thenReturn(selectStatement); // 设置模拟行为：返回查询用的Statement
    ResultSet resultSet = mock(ResultSet.class); // 创建ResultSet模拟
    when(resultSet.next()).thenReturn(true); // 设置模拟行为：next()返回true，表示结果集不为空
    when(selectStatement.executeQuery(anyString())).thenReturn(resultSet); // 设置模拟行为：执行查询返回非空的结果集

    // Act
    service.deleteVirtualTablesTableIfEmpty(connection); // 调用被测试方法，表不为空时不应该删除

    // Assert
    ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class); // 创建参数捕获器
    verify(selectStatement).executeQuery(captor.capture()); // 验证查询方法被调用
    assertThat(captor.getValue()).isEqualTo("SELECT * FROM `scalardb`.`virtual_tables`"); // 断言查询语句正确
    verify(selectStatement, never()).execute(anyString()); // 验证execute方法从未被调用，说明没有执行删除操作
  }

  @Test
  public void insertIntoVirtualTablesTable_ShouldInsertVirtualTableMetadata() throws Exception { // 测试方法：应该成功向虚拟表元数据表中插入虚拟表元数据
    // Arrange
    PreparedStatement preparedStatement = mock(PreparedStatement.class); // 创建PreparedStatement模拟，用于执行带参数的SQL语句
    when(connection.prepareStatement(anyString())).thenReturn(preparedStatement); // 设置模拟行为：返回PreparedStatement对象

    String namespace = "ns"; // 定义命名空间名称
    String table = "vtable"; // 定义虚拟表名称
    String leftSourceNamespace = "ns"; // 定义左源表的命名空间
    String leftSourceTable = "left_table"; // 定义左源表名称
    String rightSourceNamespace = "ns"; // 定义右源表的命名空间
    String rightSourceTable = "right_table"; // 定义右源表名称
    VirtualTableJoinType joinType = VirtualTableJoinType.INNER; // 定义连接类型为内连接
    String attributes = ""; // 定义属性字符串，此处为空

    // Act
    service.insertIntoVirtualTablesTable( // 调用被测试方法，插入虚拟表元数据
        connection, // 数据库连接
        namespace, // 命名空间
        table, // 虚拟表名
        leftSourceNamespace, // 左源表命名空间
        leftSourceTable, // 左源表名
        rightSourceNamespace, // 右源表命名空间
        rightSourceTable, // 右源表名
        joinType, // 连接类型
        attributes); // 属性

    // Assert
    ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class); // 创建参数捕获器
    verify(connection).prepareStatement(captor.capture()); // 验证prepareStatement方法被调用
    assertThat(captor.getValue()) // 断言捕获的SQL语句
        .isEqualTo("INSERT INTO `scalardb`.`virtual_tables` VALUES (?,?,?,?,?)"); // 期望等于带5个参数占位符的INSERT语句
    verify(preparedStatement).setString(1, "ns.vtable"); // 验证第一个参数设置为"ns.vtable"（完整表名）
    verify(preparedStatement).setString(2, "ns.left_table"); // 验证第二个参数设置为"ns.left_table"（左源表完整表名）
    verify(preparedStatement).setString(3, "ns.right_table"); // 验证第三个参数设置为"ns.right_table"（右源表完整表名）
    verify(preparedStatement).setString(4, "INNER"); // 验证第四个参数设置为"INNER"（连接类型）
    verify(preparedStatement).setString(5, ""); // 验证第五个参数设置为空字符串（属性）
    verify(preparedStatement).execute(); // 验证execute方法被调用，执行插入操作
  }

  @Test
  public void deleteFromVirtualTablesTable_ShouldDeleteVirtualTableMetadata() throws Exception { // 测试方法：应该成功从虚拟表元数据表中删除虚拟表元数据
    // Arrange
    PreparedStatement preparedStatement = mock(PreparedStatement.class); // 创建PreparedStatement模拟
    when(connection.prepareStatement(anyString())).thenReturn(preparedStatement); // 设置模拟行为：返回PreparedStatement对象

    String namespace = "ns"; // 定义命名空间名称
    String table = "vtable"; // 定义虚拟表名称

    // Act
    service.deleteFromVirtualTablesTable(connection, namespace, table); // 调用被测试方法，删除指定虚拟表的元数据

    // Assert
    ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class); // 创建参数捕获器
    verify(connection).prepareStatement(captor.capture()); // 验证prepareStatement方法被调用
    assertThat(captor.getValue()) // 断言捕获的SQL语句
        .isEqualTo("DELETE FROM `scalardb`.`virtual_tables` WHERE `full_table_name` = ?"); // 期望等于带参数的DELETE语句，根据完整表名删除
    verify(preparedStatement).setString(1, "ns.vtable"); // 验证第一个参数设置为"ns.vtable"（要删除的完整表名）
    verify(preparedStatement).execute(); // 验证execute方法被调用，执行删除操作
  }

  @Test
  public void getVirtualTableInfo_VirtualTableExists_ShouldReturnVirtualTableInfo() // 测试方法：当虚拟表存在时，应该返回虚拟表信息对象
      throws Exception { // 声明可能抛出异常
    // Arrange
    Statement checkStatement = mock(Statement.class); // 创建用于检查表是否存在的Statement模拟
    when(connection.createStatement()).thenReturn(checkStatement); // 设置模拟行为：返回检查用的Statement

    PreparedStatement preparedStatement = mock(PreparedStatement.class); // 创建PreparedStatement模拟，用于查询虚拟表信息
    when(connection.prepareStatement(anyString())).thenReturn(preparedStatement); // 设置模拟行为：返回PreparedStatement对象
    ResultSet resultSet = mock(ResultSet.class); // 创建ResultSet模拟
    when(resultSet.next()).thenReturn(true); // 设置模拟行为：next()返回true，表示查询到结果
    when(resultSet.getString("full_table_name")).thenReturn("ns.vtable"); // 设置模拟行为：返回完整表名
    when(resultSet.getString("left_source_table_full_table_name")).thenReturn("ns.left_table"); // 设置模拟行为：返回左源表完整表名
    when(resultSet.getString("right_source_table_full_table_name")).thenReturn("ns.right_table"); // 设置模拟行为：返回右源表完整表名
    when(resultSet.getString("join_type")).thenReturn("INNER"); // 设置模拟行为：返回连接类型
    when(preparedStatement.executeQuery()).thenReturn(resultSet); // 设置模拟行为：执行查询返回结果集

    String namespace = "ns"; // 定义命名空间名称
    String table = "vtable"; // 定义虚拟表名称

    // Act
    VirtualTableInfo virtualTableInfo = service.getVirtualTableInfo(connection, namespace, table); // 调用被测试方法，获取虚拟表信息

    // Assert
    assertThat(virtualTableInfo).isNotNull(); // 断言返回的虚拟表信息对象不为null
    assertThat(virtualTableInfo.getNamespaceName()).isEqualTo("ns"); // 断言命名空间名称正确
    assertThat(virtualTableInfo.getTableName()).isEqualTo("vtable"); // 断言虚拟表名称正确
    assertThat(virtualTableInfo.getLeftSourceNamespaceName()).isEqualTo("ns"); // 断言左源表命名空间名称正确
    assertThat(virtualTableInfo.getLeftSourceTableName()).isEqualTo("left_table"); // 断言左源表名称正确
    assertThat(virtualTableInfo.getRightSourceNamespaceName()).isEqualTo("ns"); // 断言右源表命名空间名称正确
    assertThat(virtualTableInfo.getRightSourceTableName()).isEqualTo("right_table"); // 断言右源表名称正确
    assertThat(virtualTableInfo.getJoinType()).isEqualTo(VirtualTableJoinType.INNER); // 断言连接类型为内连接

    ArgumentCaptor<String> checkCaptor = ArgumentCaptor.forClass(String.class); // 创建参数捕获器用于检查语句
    verify(checkStatement).execute(checkCaptor.capture()); // 验证execute方法被调用
    assertThat(checkCaptor.getValue()) // 断言检查语句
        .isEqualTo("SELECT 1 FROM `scalardb`.`virtual_tables` LIMIT 1"); // 期望等于检查表是否存在的SQL语句

    ArgumentCaptor<String> selectCaptor = ArgumentCaptor.forClass(String.class); // 创建参数捕获器用于查询语句
    verify(connection).prepareStatement(selectCaptor.capture()); // 验证prepareStatement方法被调用
    assertThat(selectCaptor.getValue()) // 断言查询语句
        .isEqualTo("SELECT * FROM `scalardb`.`virtual_tables` WHERE `full_table_name` = ?"); // 期望等于根据完整表名查询的SQL语句
    verify(preparedStatement).setString(1, "ns.vtable"); // 验证第一个参数设置为"ns.vtable"
  }

  @Test
  public void getVirtualTableInfo_VirtualTableDoesNotExist_ShouldReturnNull() // 测试方法：当虚拟表不存在时，应该返回null
      throws Exception { // 声明可能抛出异常
    // Arrange
    Statement checkStatement = mock(Statement.class); // 创建用于检查表是否存在的Statement模拟
    when(connection.createStatement()).thenReturn(checkStatement); // 设置模拟行为：返回检查用的Statement

    PreparedStatement preparedStatement = mock(PreparedStatement.class); // 创建PreparedStatement模拟
    when(connection.prepareStatement(anyString())).thenReturn(preparedStatement); // 设置模拟行为：返回PreparedStatement对象
    ResultSet resultSet = mock(ResultSet.class); // 创建ResultSet模拟
    when(resultSet.next()).thenReturn(false); // 设置模拟行为：next()返回false，表示未查询到结果
    when(preparedStatement.executeQuery()).thenReturn(resultSet); // 设置模拟行为：执行查询返回空结果集

    String namespace = "ns"; // 定义命名空间名称
    String table = "vtable"; // 定义虚拟表名称

    // Act
    VirtualTableInfo virtualTableInfo = service.getVirtualTableInfo(connection, namespace, table); // 调用被测试方法，获取虚拟表信息

    // Assert
    assertThat(virtualTableInfo).isNull(); // 断言返回的虚拟表信息对象为null

    ArgumentCaptor<String> checkCaptor = ArgumentCaptor.forClass(String.class); // 创建参数捕获器用于检查语句
    verify(checkStatement).execute(checkCaptor.capture()); // 验证execute方法被调用
    assertThat(checkCaptor.getValue()) // 断言检查语句
        .isEqualTo("SELECT 1 FROM `scalardb`.`virtual_tables` LIMIT 1"); // 期望等于检查表是否存在的SQL语句

    ArgumentCaptor<String> selectCaptor = ArgumentCaptor.forClass(String.class); // 创建参数捕获器用于查询语句
    verify(connection).prepareStatement(selectCaptor.capture()); // 验证prepareStatement方法被调用
    assertThat(selectCaptor.getValue()) // 断言查询语句
        .isEqualTo("SELECT * FROM `scalardb`.`virtual_tables` WHERE `full_table_name` = ?"); // 期望等于根据完整表名查询的SQL语句
    verify(preparedStatement).setString(1, "ns.vtable"); // 验证第一个参数设置为"ns.vtable"
  }

  @Test
  public void getVirtualTableInfo_MetadataTableDoesNotExist_ShouldReturnNull() // 测试方法：当元数据表不存在时，应该返回null
      throws Exception { // 声明可能抛出异常
    // Arrange
    Statement statement = mock(Statement.class); // 创建Statement模拟
    when(connection.createStatement()).thenReturn(statement); // 设置模拟行为：返回Statement对象
    SQLException sqlException = new SQLException("Table doesn't exist", "42S02", 1146); // 创建模拟的SQL异常，错误码42S02表示表不存在，错误码1146是MySQL的表不存在错误
    when(statement.execute(anyString())).thenThrow(sqlException); // 设置模拟行为：执行任何SQL语句时抛出表不存在的异常

    String namespace = "ns"; // 定义命名空间名称
    String table = "vtable"; // 定义虚拟表名称

    // Act
    VirtualTableInfo virtualTableInfo = service.getVirtualTableInfo(connection, namespace, table); // 调用被测试方法，获取虚拟表信息

    // Assert
    assertThat(virtualTableInfo).isNull(); // 断言返回的虚拟表信息对象为null

    ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class); // 创建参数捕获器
    verify(statement).execute(captor.capture()); // 验证execute方法被调用
    assertThat(captor.getValue()).isEqualTo("SELECT 1 FROM `scalardb`.`virtual_tables` LIMIT 1"); // 断言捕获的SQL语句是检查表是否存在的语句
  }

  @Test
  public void getVirtualTableInfosBySourceTable_ShouldReturnVirtualTableInfos() // 测试方法：应该返回使用指定源表的所有虚拟表信息
      throws Exception { // 声明可能抛出异常
    // Arrange
    Statement checkStatement = mock(Statement.class); // 创建用于检查表是否存在的Statement模拟
    when(connection.createStatement()).thenReturn(checkStatement); // 设置模拟行为：返回检查用的Statement

    PreparedStatement preparedStatement = mock(PreparedStatement.class); // 创建PreparedStatement模拟，用于查询虚拟表信息
    when(connection.prepareStatement(anyString())).thenReturn(preparedStatement); // 设置模拟行为：返回PreparedStatement对象
    ResultSet resultSet = mock(ResultSet.class); // 创建ResultSet模拟
    when(resultSet.next()).thenReturn(true, true, false); // 设置模拟行为：next()依次返回true、true、false，表示查询到2条记录
    when(resultSet.getString("full_table_name")).thenReturn("ns.vtable1", "ns.vtable2"); // 设置模拟行为：依次返回两个虚拟表的完整表名
    when(resultSet.getString("left_source_table_full_table_name")) // 设置模拟行为：返回左源表完整表名
        .thenReturn("ns.source_table", "ns.left_table"); // 第一个虚拟表的左源表是source_table，第二个是left_table
    when(resultSet.getString("right_source_table_full_table_name")) // 设置模拟行为：返回右源表完整表名
        .thenReturn("ns.right_table", "ns.source_table"); // 第一个虚拟表的右源表是right_table，第二个是source_table
    when(resultSet.getString("join_type")).thenReturn("INNER", "LEFT_OUTER"); // 设置模拟行为：依次返回INNER和LEFT_OUTER连接类型
    when(preparedStatement.executeQuery()).thenReturn(resultSet); // 设置模拟行为：执行查询返回结果集

    String sourceNamespace = "ns"; // 定义源表命名空间名称
    String sourceTable = "source_table"; // 定义源表名称

    // Act
    List<VirtualTableInfo> virtualTableInfos = // 调用被测试方法，获取使用指定源表的所有虚拟表信息
        service.getVirtualTableInfosBySourceTable(connection, sourceNamespace, sourceTable); // 传入数据库连接、源表命名空间和源表名称

    // Assert
    assertThat(virtualTableInfos).hasSize(2); // 断言返回的虚拟表信息列表包含2个元素
    assertThat(virtualTableInfos.get(0).getNamespaceName()).isEqualTo("ns"); // 断言第一个虚拟表的命名空间名称正确
    assertThat(virtualTableInfos.get(0).getTableName()).isEqualTo("vtable1"); // 断言第一个虚拟表的名称正确
    assertThat(virtualTableInfos.get(0).getLeftSourceTableName()).isEqualTo("source_table"); // 断言第一个虚拟表的左源表名称为source_table
    assertThat(virtualTableInfos.get(0).getJoinType()).isEqualTo(VirtualTableJoinType.INNER); // 断言第一个虚拟表的连接类型为INNER
    assertThat(virtualTableInfos.get(1).getTableName()).isEqualTo("vtable2"); // 断言第二个虚拟表的名称正确
    assertThat(virtualTableInfos.get(1).getRightSourceTableName()).isEqualTo("source_table"); // 断言第二个虚拟表的右源表名称为source_table
    assertThat(virtualTableInfos.get(1).getJoinType()).isEqualTo(VirtualTableJoinType.LEFT_OUTER); // 断言第二个虚拟表的连接类型为LEFT_OUTER

    ArgumentCaptor<String> checkCaptor = ArgumentCaptor.forClass(String.class); // 创建参数捕获器用于检查语句
    verify(checkStatement).execute(checkCaptor.capture()); // 验证execute方法被调用
    assertThat(checkCaptor.getValue()) // 断言检查语句
        .isEqualTo("SELECT 1 FROM `scalardb`.`virtual_tables` LIMIT 1"); // 期望等于检查表是否存在的SQL语句

    ArgumentCaptor<String> selectCaptor = ArgumentCaptor.forClass(String.class); // 创建参数捕获器用于查询语句
    verify(connection).prepareStatement(selectCaptor.capture()); // 验证prepareStatement方法被调用
    assertThat(selectCaptor.getValue()) // 断言查询语句
        .isEqualTo( // 期望等于查询左源表或右源表为指定表的SQL语句
            "SELECT * FROM `scalardb`.`virtual_tables` WHERE `left_source_table_full_table_name` = ? OR `right_source_table_full_table_name` = ?"); // 查询条件使用OR连接左右源表
    verify(preparedStatement).setString(1, "ns.source_table"); // 验证第一个参数设置为"ns.source_table"（左源表完整表名）
    verify(preparedStatement).setString(2, "ns.source_table"); // 验证第二个参数设置为"ns.source_table"（右源表完整表名）
  }

  @Test
  public void getVirtualTableInfosBySourceTable_MetadataTableDoesNotExist_ShouldReturnEmptyList() // 测试方法：当元数据表不存在时，应该返回空列表
      throws Exception { // 声明可能抛出异常
    // Arrange
    Statement checkStatement = mock(Statement.class); // 创建用于检查表是否存在的Statement模拟
    SQLException sqlException = new SQLException("Table doesn't exist", "42S02", 1146); // 创建模拟的SQL异常，错误码42S02表示表不存在
    when(checkStatement.execute(anyString())).thenThrow(sqlException); // 设置模拟行为：执行任何SQL语句时抛出表不存在的异常
    when(connection.createStatement()).thenReturn(checkStatement); // 设置模拟行为：返回检查用的Statement

    String sourceNamespace = "ns"; // 定义源表命名空间名称
    String sourceTable = "source_table"; // 定义源表名称

    // Act
    List<VirtualTableInfo> virtualTableInfos = // 调用被测试方法，获取使用指定源表的所有虚拟表信息
        service.getVirtualTableInfosBySourceTable(connection, sourceNamespace, sourceTable); // 传入数据库连接、源表命名空间和源表名称

    // Assert
    assertThat(virtualTableInfos).isEmpty(); // 断言返回的虚拟表信息列表为空

    ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class); // 创建参数捕获器
    verify(checkStatement).execute(captor.capture()); // 验证execute方法被调用
    assertThat(captor.getValue()).isEqualTo("SELECT 1 FROM `scalardb`.`virtual_tables` LIMIT 1"); // 断言捕获的SQL语句是检查表是否存在的语句
  }

  @Test
  public void getNamespaceTableNames_ShouldReturnTableNames() throws Exception { // 测试方法：应该返回指定命名空间下的所有虚拟表名称
    // Arrange
    Statement checkStatement = mock(Statement.class); // 创建用于检查表是否存在的Statement模拟
    when(connection.createStatement()).thenReturn(checkStatement); // 设置模拟行为：返回检查用的Statement

    PreparedStatement preparedStatement = mock(PreparedStatement.class); // 创建PreparedStatement模拟，用于查询表名
    when(connection.prepareStatement(anyString())).thenReturn(preparedStatement); // 设置模拟行为：返回PreparedStatement对象
    ResultSet resultSet = mock(ResultSet.class); // 创建ResultSet模拟
    when(resultSet.next()).thenReturn(true, true, false); // 设置模拟行为：next()依次返回true、true、false，表示查询到2条记录
    when(resultSet.getString("full_table_name")).thenReturn("ns.table1", "ns.table2"); // 设置模拟行为：依次返回两个虚拟表的完整表名
    when(preparedStatement.executeQuery()).thenReturn(resultSet); // 设置模拟行为：执行查询返回结果集

    String namespace = "ns"; // 定义命名空间名称

    // Act
    Set<String> tableNames = service.getNamespaceTableNames(connection, namespace); // 调用被测试方法，获取指定命名空间下的所有虚拟表名称

    // Assert
    assertThat(tableNames).containsExactlyInAnyOrder("table1", "table2"); // 断言返回的表名集合包含table1和table2（顺序不限）

    ArgumentCaptor<String> checkCaptor = ArgumentCaptor.forClass(String.class); // 创建参数捕获器用于检查语句
    verify(checkStatement).execute(checkCaptor.capture()); // 验证execute方法被调用
    assertThat(checkCaptor.getValue()) // 断言检查语句
        .isEqualTo("SELECT 1 FROM `scalardb`.`virtual_tables` LIMIT 1"); // 期望等于检查表是否存在的SQL语句

    ArgumentCaptor<String> selectCaptor = ArgumentCaptor.forClass(String.class); // 创建参数捕获器用于查询语句
    verify(connection).prepareStatement(selectCaptor.capture()); // 验证prepareStatement方法被调用
    assertThat(selectCaptor.getValue()) // 断言查询语句
        .isEqualTo( // 期望等于使用LIKE模糊查询指定命名空间下所有表的SQL语句
            "SELECT `full_table_name` FROM `scalardb`.`virtual_tables` WHERE `full_table_name` LIKE ?"); // 使用LIKE和通配符进行模糊匹配
    verify(preparedStatement).setString(1, "ns.%"); // 验证第一个参数设置为"ns.%"，匹配ns命名空间下的所有表
  }

  @Test
  public void getNamespaceTableNames_MetadataTableDoesNotExist_ShouldReturnEmptySet() // 测试方法：当元数据表不存在时，应该返回空集合
      throws Exception { // 声明可能抛出异常
    // Arrange
    Statement checkStatement = mock(Statement.class); // 创建用于检查表是否存在的Statement模拟
    SQLException sqlException = new SQLException("Table doesn't exist", "42S02", 1146); // 创建模拟的SQL异常，错误码42S02表示表不存在
    when(checkStatement.execute(anyString())).thenThrow(sqlException); // 设置模拟行为：执行任何SQL语句时抛出表不存在的异常
    when(connection.createStatement()).thenReturn(checkStatement); // 设置模拟行为：返回检查用的Statement

    String namespace = "ns"; // 定义命名空间名称

    // Act
    Set<String> tableNames = service.getNamespaceTableNames(connection, namespace); // 调用被测试方法，获取指定命名空间下的所有虚拟表名称

    // Assert
    assertThat(tableNames).isEmpty(); // 断言返回的表名集合为空

    ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class); // 创建参数捕获器
    verify(checkStatement).execute(captor.capture()); // 验证execute方法被调用
    assertThat(captor.getValue()).isEqualTo("SELECT 1 FROM `scalardb`.`virtual_tables` LIMIT 1"); // 断言捕获的SQL语句是检查表是否存在的语句
  }

  @Test
  public void getNamespaceNamesOfExistingTables_ShouldReturnNamespaceNames() // 测试方法：应该返回所有虚拟表所属的命名空间名称
      throws Exception { // 声明可能抛出异常
    // Arrange
    Statement checkStatement = mock(Statement.class); // 创建用于检查表是否存在的Statement模拟
    Statement selectStatement = mock(Statement.class); // 创建用于查询的Statement模拟
    when(connection.createStatement()).thenReturn(checkStatement, selectStatement); // 设置模拟行为：第一次返回检查用的Statement，第二次返回查询用的Statement

    ResultSet resultSet = mock(ResultSet.class); // 创建ResultSet模拟
    when(resultSet.next()).thenReturn(true, true, true, false); // 设置模拟行为：next()依次返回true、true、true、false，表示查询到3条记录
    when(resultSet.getString("full_table_name")) // 设置模拟行为：返回完整表名
        .thenReturn("ns1.table1", "ns1.table2", "ns2.table1"); // 依次返回三个虚拟表的完整表名，包含两个命名空间
    when(selectStatement.executeQuery(anyString())).thenReturn(resultSet); // 设置模拟行为：执行查询返回结果集

    // Act
    Set<String> namespaceNames = service.getNamespaceNamesOfExistingTables(connection); // 调用被测试方法，获取所有虚拟表所属的命名空间名称

    // Assert
    assertThat(namespaceNames).containsExactlyInAnyOrder("ns1", "ns2"); // 断言返回的命名空间名称集合包含ns1和ns2（顺序不限）

    ArgumentCaptor<String> checkCaptor = ArgumentCaptor.forClass(String.class); // 创建参数捕获器用于检查语句
    verify(checkStatement).execute(checkCaptor.capture()); // 验证execute方法被调用
    assertThat(checkCaptor.getValue()) // 断言检查语句
        .isEqualTo("SELECT 1 FROM `scalardb`.`virtual_tables` LIMIT 1"); // 期望等于检查表是否存在的SQL语句

    ArgumentCaptor<String> selectCaptor = ArgumentCaptor.forClass(String.class); // 创建参数捕获器用于查询语句
    verify(selectStatement).executeQuery(selectCaptor.capture()); // 验证executeQuery方法被调用
    assertThat(selectCaptor.getValue()) // 断言查询语句
        .isEqualTo("SELECT `full_table_name` FROM `scalardb`.`virtual_tables`"); // 期望等于查询所有完整表名的SQL语句
  }

  @Test
  public void getNamespaceNamesOfExistingTables_MetadataTableDoesNotExist_ShouldReturnEmptySet() // 测试方法：当元数据表不存在时，应该返回空集合
      throws Exception { // 声明可能抛出异常
    // Arrange
    Statement checkStatement = mock(Statement.class); // 创建用于检查表是否存在的Statement模拟
    SQLException sqlException = new SQLException("Table doesn't exist", "42S02", 1146); // 创建模拟的SQL异常，错误码42S02表示表不存在
    when(checkStatement.execute(anyString())).thenThrow(sqlException); // 设置模拟行为：执行任何SQL语句时抛出表不存在的异常
    when(connection.createStatement()).thenReturn(checkStatement); // 设置模拟行为：返回检查用的Statement

    // Act
    Set<String> namespaceNames = service.getNamespaceNamesOfExistingTables(connection); // 调用被测试方法，获取所有虚拟表所属的命名空间名称

    // Assert
    assertThat(namespaceNames).isEmpty(); // 断言返回的命名空间名称集合为空

    ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class); // 创建参数捕获器
    verify(checkStatement).execute(captor.capture()); // 验证execute方法被调用
    assertThat(captor.getValue()).isEqualTo("SELECT 1 FROM `scalardb`.`virtual_tables` LIMIT 1"); // 断言捕获的SQL语句是检查表是否存在的语句
  }
}