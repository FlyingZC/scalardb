package com.scalar.db.storage.jdbc; // JDBC存储模块的包声明，包含JDBC相关的服务实现和测试类

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库，用于测试断言
import static org.mockito.ArgumentMatchers.any; // 导入Mockito的any匹配器，用于模拟任意参数
import static org.mockito.ArgumentMatchers.anyBoolean; // 导入Mockito的anyBoolean匹配器
import static org.mockito.ArgumentMatchers.anyInt; // 导入Mockito的anyInt匹配器
import static org.mockito.ArgumentMatchers.anyList; // 导入Mockito的anyList匹配器
import static org.mockito.ArgumentMatchers.anySet; // 导入Mockito的anySet匹配器
import static org.mockito.Mockito.verify; // 导入Mockito的verify方法，用于验证方法调用
import static org.mockito.Mockito.when; // 导入Mockito的when方法，用于设置模拟对象的行为

import com.scalar.db.api.ConditionBuilder; // 导入条件构建器，用于构建操作的条件
import com.scalar.db.api.Delete; // 导入Delete操作类，表示删除操作
import com.scalar.db.api.Get; // 导入Get操作类，表示查询操作
import com.scalar.db.api.Operation; // 导入Operation接口，是所有数据库操作的基类
import com.scalar.db.api.Put; // 导入Put操作类，表示插入或更新操作
import com.scalar.db.api.Scan; // 导入Scan操作类，表示扫描操作
import com.scalar.db.api.ScanAll; // 导入ScanAll操作类，表示全表扫描操作
import com.scalar.db.api.Scanner; // 导入Scanner接口，用于扫描结果集的迭代器
import com.scalar.db.api.TableMetadata; // 导入表元数据类，描述表的结构
import com.scalar.db.common.TableMetadataManager; // 导入表元数据管理器，用于管理表的元数据
import com.scalar.db.common.checker.OperationChecker; // 导入操作检查器，用于验证操作的有效性
import com.scalar.db.io.DataType; // 导入数据类型枚举，定义支持的数据类型
import com.scalar.db.io.Key; // 导入Key类，表示数据库的键
import com.scalar.db.storage.jdbc.query.DeleteQuery; // 导入删除查询类
import com.scalar.db.storage.jdbc.query.InsertQuery; // 导入插入查询类
import com.scalar.db.storage.jdbc.query.QueryBuilder; // 导入查询构建器接口，用于构建各种SQL查询
import com.scalar.db.storage.jdbc.query.SelectQuery; // 导入选择查询类
import com.scalar.db.storage.jdbc.query.UpdateQuery; // 导入更新查询类
import com.scalar.db.storage.jdbc.query.UpsertQuery; // 导入Upsert查询类，即插入或更新
import java.sql.Connection; // 导入JDBC连接接口，表示与数据库的连接
import java.sql.PreparedStatement; // 导入预编译语句接口，用于执行预编译的SQL语句
import java.sql.ResultSet; // 导入结果集接口，表示查询结果
import java.sql.SQLException; // 导入SQL异常类，表示SQL操作中的错误
import java.util.Arrays; // 导入Arrays工具类，提供数组操作的方法
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记在每个测试方法前执行的方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.mockito.Answers; // 导入Mockito的Answers枚举，定义模拟对象的默认返回值策略
import org.mockito.Mock; // 导入Mockito的Mock注解，用于创建模拟对象
import org.mockito.MockitoAnnotations; // 导入MockitoAnnotations类，用于初始化Mock注解

public class JdbcServiceTest { // JdbcService的单元测试类，测试JDBC服务的各种操作功能

  private static final int SCAN_FETCH_SIZE = 10; // 定义扫描操作的fetch大小，控制结果集的批量获取大小
  private static final String NAMESPACE = "ns"; // 定义测试用的命名空间名称
  private static final String TABLE = "tbl"; // 定义测试用的表名称

  @Mock private QueryBuilder queryBuilder; // 模拟查询构建器，用于构建SQL查询语句
  @Mock private OperationChecker operationChecker; // 模拟操作检查器，用于验证操作的有效性
  @Mock private TableMetadataManager tableMetadataManager; // 模拟表元数据管理器，用于获取表结构信息
  @Mock private RdbEngineStrategy rdbEngine; // 模拟关系数据库引擎策略，用于处理不同数据库引擎的差异

  @Mock private SelectQuery.Builder selectQueryBuilder; // 模拟选择查询构建器，用于构建SELECT查询
  @Mock private SelectQuery selectQuery; // 模拟选择查询对象，表示一个SELECT查询
  @Mock private UpsertQuery.Builder upsertQueryBuilder; // 模拟Upsert查询构建器，用于构建INSERT ON DUPLICATE UPDATE查询
  @Mock private UpsertQuery upsertQuery; // 模拟Upsert查询对象
  @Mock private DeleteQuery.Builder deleteQueryBuilder; // 模拟删除查询构建器，用于构建DELETE查询
  @Mock private DeleteQuery deleteQuery; // 模拟删除查询对象
  @Mock private UpdateQuery.Builder updateQueryBuilder; // 模拟更新查询构建器，用于构建UPDATE查询
  @Mock private UpdateQuery updateQuery; // 模拟更新查询对象
  @Mock private InsertQuery.Builder insertQueryBuilder; // 模拟插入查询构建器，用于构建INSERT查询
  @Mock private InsertQuery insertQuery; // 模拟插入查询对象

  @Mock(answer = Answers.RETURNS_DEEP_STUBS) // 使用RETURNS_DEEP_STUBS策略，允许链式调用mock对象的方法
  private Connection connection; // 模拟数据库连接对象，用于与数据库交互

  @Mock private PreparedStatement preparedStatement; // 模拟预编译语句对象，用于执行SQL语句
  @Mock private ResultSet resultSet; // 模拟结果集对象，表示查询返回的数据
  @Mock private SQLException sqlException; // 模拟SQL异常对象，用于测试异常处理

  private JdbcService jdbcService; // 被测试的JdbcService实例，提供JDBC数据库操作服务

  @BeforeEach // 在每个测试方法执行前运行，用于初始化测试环境
  public void setUp() throws Exception { // 测试设置方法，初始化所有模拟对象和被测试的服务实例
    MockitoAnnotations.openMocks(this).close(); // 初始化所有@Mock注解标记的模拟对象
    jdbcService = // 创建JdbcService实例，注入所有依赖的模拟对象
        new JdbcService(
            tableMetadataManager, operationChecker, rdbEngine, queryBuilder, SCAN_FETCH_SIZE);

    // Arrange // 测试准备阶段，设置模拟对象的行为
    when(tableMetadataManager.getTableMetadata(any(Operation.class))) // 当调用获取表元数据方法时
        .thenReturn( // 返回一个预定义的表元数据对象
            TableMetadata.newBuilder() // 使用构建器模式创建表元数据
                .addColumn("p1", DataType.TEXT) // 添加列p1，类型为TEXT
                .addColumn("v1", DataType.TEXT) // 添加列v1，类型为TEXT
                .addPartitionKey("p1") // 设置p1为分区键
                .build()); // 构建表元数据对象
    when(connection.getMetaData().getURL()).thenReturn("jdbc:mysql://localhost:3306/"); // 模拟连接元数据返回MySQL数据库URL
  }

  @Test // 标记这是一个测试方法
  public void whenGetOperationExecuted_shouldCallQueryBuilder() throws Exception { // 测试Get操作执行时是否正确调用了查询构建器
    // Arrange // 测试准备阶段，设置模拟对象的行为
    when(queryBuilder.select(any())).thenReturn(selectQueryBuilder); // 当调用select方法时返回选择查询构建器
    when(selectQueryBuilder.from(any(), any(), any())).thenReturn(selectQueryBuilder); // 当调用from方法时返回选择查询构建器
    when(selectQueryBuilder.where(any(), any(), anySet())).thenReturn(selectQueryBuilder); // 当调用where方法时返回选择查询构建器
    when(selectQueryBuilder.build()).thenReturn(selectQuery); // 当调用build方法时返回选择查询对象
    when(connection.prepareStatement(any())).thenReturn(preparedStatement); // 当调用prepareStatement时返回预编译语句
    when(preparedStatement.executeQuery()).thenReturn(resultSet); // 当调用executeQuery时返回结果集
    when(resultSet.next()).thenReturn(false); // 当调用next时返回false，表示结果集为空

    // Act // 测试执行阶段，调用被测试的方法
    Get get = // 创建一个Get操作对象
        Get.newBuilder() // 使用构建器模式创建Get操作
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("p1", "val")) // 设置分区键
            .build(); // 构建Get操作对象
    jdbcService.get(get, connection); // 调用JdbcService的get方法执行查询

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(operationChecker).check(any(Get.class)); // 验证是否调用了操作检查器检查Get操作
    verify(queryBuilder).select(any()); // 验证是否调用了查询构建器的select方法
  }

  @Test // 标记这是一个测试方法
  public void whenGetScannerExecuted_withScan_shouldCallQueryBuilder() throws Exception { // 测试使用Scan操作获取Scanner时是否正确调用了查询构建器
    // Arrange // 测试准备阶段，设置模拟对象的行为
    when(queryBuilder.select(any())).thenReturn(selectQueryBuilder); // 当调用select方法时返回选择查询构建器

    when(selectQueryBuilder.from(any(), any(), any())).thenReturn(selectQueryBuilder); // 当调用from方法时返回选择查询构建器
    when(selectQueryBuilder.where(any(), any(), anyBoolean(), any(), anyBoolean(), anySet())) // 当调用where方法时
        .thenReturn(selectQueryBuilder); // 返回选择查询构建器
    when(selectQueryBuilder.orderBy(any())).thenReturn(selectQueryBuilder); // 当调用orderBy方法时返回选择查询构建器
    when(selectQueryBuilder.limit(anyInt())).thenReturn(selectQueryBuilder); // 当调用limit方法时返回选择查询构建器
    when(selectQueryBuilder.build()).thenReturn(selectQuery); // 当调用build方法时返回选择查询对象

    when(connection.prepareStatement(any())).thenReturn(preparedStatement); // 当调用prepareStatement时返回预编译语句
    when(preparedStatement.executeQuery()).thenReturn(resultSet); // 当调用executeQuery时返回结果集
    when(resultSet.next()).thenReturn(false); // 当调用next时返回false，表示结果集为空

    // Act // 测试执行阶段，调用被测试的方法
    Scan scan = // 创建一个Scan操作对象
        Scan.newBuilder() // 使用构建器模式创建Scan操作
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("p1", "val")) // 设置分区键
            .build(); // 构建Scan操作对象
    Scanner scanner = jdbcService.getScanner(scan, connection); // 调用JdbcService的getScanner方法获取扫描器

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(operationChecker).check(any(Scan.class)); // 验证是否调用了操作检查器检查Scan操作
    verify(queryBuilder).select(any()); // 验证是否调用了查询构建器的select方法
    verify(preparedStatement).setFetchSize(SCAN_FETCH_SIZE); // 验证是否设置了fetch大小

    assertThat(scanner).isNotNull(); // 断言扫描器不为空
    assertThat(scanner).isInstanceOf(ScannerImpl.class); // 断言扫描器是ScannerImpl类的实例
  }

  @Test // 标记这是一个测试方法
  public void whenGetScannerExecuted_withScanAll_shouldCallQueryBuilder() throws Exception { // 测试使用ScanAll操作获取Scanner时是否正确调用了查询构建器
    // Arrange // 测试准备阶段，设置模拟对象的行为
    when(queryBuilder.select(any())).thenReturn(selectQueryBuilder); // 当调用select方法时返回选择查询构建器

    when(selectQueryBuilder.from(any(), any(), any())).thenReturn(selectQueryBuilder); // 当调用from方法时返回选择查询构建器
    when(selectQueryBuilder.where(any())).thenReturn(selectQueryBuilder); // 当调用where方法时返回选择查询构建器
    when(selectQueryBuilder.orderBy(any())).thenReturn(selectQueryBuilder); // 当调用orderBy方法时返回选择查询构建器
    when(selectQueryBuilder.limit(anyInt())).thenReturn(selectQueryBuilder); // 当调用limit方法时返回选择查询构建器
    when(selectQueryBuilder.build()).thenReturn(selectQuery); // 当调用build方法时返回选择查询对象

    when(connection.prepareStatement(any())).thenReturn(preparedStatement); // 当调用prepareStatement时返回预编译语句
    when(preparedStatement.executeQuery()).thenReturn(resultSet); // 当调用executeQuery时返回结果集
    when(resultSet.next()).thenReturn(false); // 当调用next时返回false，表示结果集为空

    // Act // 测试执行阶段，调用被测试的方法
    Scan scan = Scan.newBuilder().namespace(NAMESPACE).table(TABLE).all().build(); // 创建一个ScanAll操作对象
    Scanner scanner = jdbcService.getScanner(scan, connection); // 调用JdbcService的getScanner方法获取扫描器

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(operationChecker).check(any(ScanAll.class)); // 验证是否调用了操作检查器检查ScanAll操作
    verify(queryBuilder).select(any()); // 验证是否调用了查询构建器的select方法
    verify(preparedStatement).setFetchSize(SCAN_FETCH_SIZE); // 验证是否设置了fetch大小

    assertThat(scanner).isNotNull(); // 断言扫描器不为空
    assertThat(scanner).isInstanceOf(ScannerImpl.class); // 断言扫描器是ScannerImpl类的实例
  }

  @Test // 标记这是一个测试方法
  public void whenGetScannerExecuted_withCrossPartitionScan_shouldCallQueryBuilder() // 测试跨分区扫描获取Scanner时是否正确调用了查询构建器
      throws Exception { // 可能抛出异常
    // Arrange // 测试准备阶段，设置模拟对象的行为
    when(queryBuilder.select(any())).thenReturn(selectQueryBuilder); // 当调用select方法时返回选择查询构建器

    when(selectQueryBuilder.from(any(), any(), any())).thenReturn(selectQueryBuilder); // 当调用from方法时返回选择查询构建器
    when(selectQueryBuilder.where(anySet())).thenReturn(selectQueryBuilder); // 当调用where方法时返回选择查询构建器
    when(selectQueryBuilder.orderBy(any())).thenReturn(selectQueryBuilder); // 当调用orderBy方法时返回选择查询构建器
    when(selectQueryBuilder.limit(anyInt())).thenReturn(selectQueryBuilder); // 当调用limit方法时返回选择查询构建器
    when(selectQueryBuilder.build()).thenReturn(selectQuery); // 当调用build方法时返回选择查询对象

    when(connection.prepareStatement(any())).thenReturn(preparedStatement); // 当调用prepareStatement时返回预编译语句
    when(preparedStatement.executeQuery()).thenReturn(resultSet); // 当调用executeQuery时返回结果集
    when(resultSet.next()).thenReturn(false); // 当调用next时返回false，表示结果集为空

    // Act // 测试执行阶段，调用被测试的方法
    Scan scan = // 创建一个跨分区Scan操作对象
        Scan.newBuilder() // 使用构建器模式创建Scan操作
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .all() // 设置为全表扫描
            .where(ConditionBuilder.column("column").isEqualToInt(10)) // 添加条件：column等于10
            .build(); // 构建Scan操作对象
    Scanner scanner = jdbcService.getScanner(scan, connection); // 调用JdbcService的getScanner方法获取扫描器

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(operationChecker).check(any(ScanAll.class)); // 验证是否调用了操作检查器检查ScanAll操作
    verify(queryBuilder).select(any()); // 验证是否调用了查询构建器的select方法
    verify(queryBuilder.select(any())).from(any(), any(), any()); // 验证是否调用了from方法
    verify(queryBuilder.select(any())).where(anySet()); // 验证是否调用了where方法
    verify(queryBuilder.select(any())).orderBy(anyList()); // 验证是否调用了orderBy方法
    verify(queryBuilder.select(any())).limit(anyInt()); // 验证是否调用了limit方法
    verify(preparedStatement).setFetchSize(SCAN_FETCH_SIZE); // 验证是否设置了fetch大小

    assertThat(scanner).isNotNull(); // 断言扫描器不为空
    assertThat(scanner).isInstanceOf(ScannerImpl.class); // 断言扫描器是ScannerImpl类的实例
  }

  @Test // 标记这是一个测试方法
  public void whenScanExecuted_withScan_shouldCallQueryBuilder() throws Exception { // 测试使用Scan操作执行扫描时是否正确调用了查询构建器
    // Arrange // 测试准备阶段，设置模拟对象的行为
    when(queryBuilder.select(any())).thenReturn(selectQueryBuilder); // 当调用select方法时返回选择查询构建器

    when(selectQueryBuilder.from(any(), any(), any())).thenReturn(selectQueryBuilder); // 当调用from方法时返回选择查询构建器
    when(selectQueryBuilder.where(any(), any(), anyBoolean(), any(), anyBoolean(), anySet())) // 当调用where方法时
        .thenReturn(selectQueryBuilder); // 返回选择查询构建器
    when(selectQueryBuilder.orderBy(any())).thenReturn(selectQueryBuilder); // 当调用orderBy方法时返回选择查询构建器
    when(selectQueryBuilder.limit(anyInt())).thenReturn(selectQueryBuilder); // 当调用limit方法时返回选择查询构建器
    when(selectQueryBuilder.build()).thenReturn(selectQuery); // 当调用build方法时返回选择查询对象

    when(connection.prepareStatement(any())).thenReturn(preparedStatement); // 当调用prepareStatement时返回预编译语句
    when(preparedStatement.executeQuery()).thenReturn(resultSet); // 当调用executeQuery时返回结果集
    when(resultSet.next()).thenReturn(false); // 当调用next时返回false，表示结果集为空

    // Act // 测试执行阶段，调用被测试的方法
    Scan scan = // 创建一个Scan操作对象
        Scan.newBuilder() // 使用构建器模式创建Scan操作
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("p1", "val")) // 设置分区键
            .build(); // 构建Scan操作对象
    jdbcService.scan(scan, connection); // 调用JdbcService的scan方法执行扫描

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(operationChecker).check(any(Scan.class)); // 验证是否调用了操作检查器检查Scan操作
    verify(queryBuilder).select(any()); // 验证是否调用了查询构建器的select方法
  }

  @Test // 标记这是一个测试方法
  public void whenScanExecuted_withScanAll_shouldCallQueryBuilder() throws Exception { // 测试使用ScanAll操作执行扫描时是否正确调用了查询构建器
    // Arrange // 测试准备阶段，设置模拟对象的行为
    when(queryBuilder.select(any())).thenReturn(selectQueryBuilder); // 当调用select方法时返回选择查询构建器

    when(selectQueryBuilder.from(any(), any(), any())).thenReturn(selectQueryBuilder); // 当调用from方法时返回选择查询构建器
    when(selectQueryBuilder.where(any())).thenReturn(selectQueryBuilder); // 当调用where方法时返回选择查询构建器
    when(selectQueryBuilder.orderBy(any())).thenReturn(selectQueryBuilder); // 当调用orderBy方法时返回选择查询构建器
    when(selectQueryBuilder.limit(anyInt())).thenReturn(selectQueryBuilder); // 当调用limit方法时返回选择查询构建器
    when(selectQueryBuilder.build()).thenReturn(selectQuery); // 当调用build方法时返回选择查询对象

    when(connection.prepareStatement(any())).thenReturn(preparedStatement); // 当调用prepareStatement时返回预编译语句
    when(preparedStatement.executeQuery()).thenReturn(resultSet); // 当调用executeQuery时返回结果集
    when(resultSet.next()).thenReturn(false); // 当调用next时返回false，表示结果集为空

    // Act // 测试执行阶段，调用被测试的方法
    Scan scanAll = Scan.newBuilder().namespace(NAMESPACE).table(TABLE).all().build(); // 创建一个ScanAll操作对象
    jdbcService.scan(scanAll, connection); // 调用JdbcService的scan方法执行扫描

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(operationChecker).check(any(ScanAll.class)); // 验证是否调用了操作检查器检查ScanAll操作
    verify(queryBuilder).select(any()); // 验证是否调用了查询构建器的select方法
  }

  @Test // 标记这是一个测试方法
  public void whenScanExecuted_withCrossPartitionScan_shouldCallQueryBuilder() throws Exception { // 测试跨分区扫描时是否正确调用了查询构建器
    // Arrange // 测试准备阶段，设置模拟对象的行为
    when(queryBuilder.select(any())).thenReturn(selectQueryBuilder); // 当调用select方法时返回选择查询构建器
    when(selectQueryBuilder.from(any(), any(), any())).thenReturn(selectQueryBuilder); // 当调用from方法时返回选择查询构建器
    when(selectQueryBuilder.where(any())).thenReturn(selectQueryBuilder); // 当调用where方法时返回选择查询构建器
    when(selectQueryBuilder.orderBy(any())).thenReturn(selectQueryBuilder); // 当调用orderBy方法时返回选择查询构建器
    when(selectQueryBuilder.limit(anyInt())).thenReturn(selectQueryBuilder); // 当调用limit方法时返回选择查询构建器
    when(selectQueryBuilder.build()).thenReturn(selectQuery); // 当调用build方法时返回选择查询对象

    when(connection.prepareStatement(any())).thenReturn(preparedStatement); // 当调用prepareStatement时返回预编译语句
    when(preparedStatement.executeQuery()).thenReturn(resultSet); // 当调用executeQuery时返回结果集
    when(resultSet.next()).thenReturn(false); // 当调用next时返回false，表示结果集为空

    // Act // 测试执行阶段，调用被测试的方法
    Scan scan = // 创建一个跨分区Scan操作对象
        Scan.newBuilder() // 使用构建器模式创建Scan操作
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .all() // 设置为全表扫描
            .where(ConditionBuilder.column("p1").isLessThanText("val")) // 添加条件：p1小于val
            .build(); // 构建Scan操作对象
    jdbcService.scan(scan, connection); // 调用JdbcService的scan方法执行扫描

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(operationChecker).check(any(ScanAll.class)); // 验证是否调用了操作检查器检查ScanAll操作
    verify(queryBuilder).select(any()); // 验证是否调用了查询构建器的select方法
    verify(selectQueryBuilder).from(any(), any(), any()); // 验证是否调用了from方法
    verify(selectQueryBuilder).where(any()); // 验证是否调用了where方法
    verify(selectQueryBuilder).orderBy(any()); // 验证是否调用了orderBy方法
    verify(selectQueryBuilder).limit(anyInt()); // 验证是否调用了limit方法
  }

  @Test // 标记这是一个测试方法
  public void whenPutOperationExecuted_shouldReturnTrueAndCallQueryBuilder() throws Exception { // 测试Put操作执行时是否返回true并正确调用了查询构建器
    // Arrange // 测试准备阶段，设置模拟对象的行为
    when(queryBuilder.upsertInto(any(), any(), any())).thenReturn(upsertQueryBuilder); // 当调用upsertInto方法时返回Upsert查询构建器
    when(upsertQueryBuilder.values(any(), any(), any())).thenReturn(upsertQueryBuilder); // 当调用values方法时返回Upsert查询构建器
    when(upsertQueryBuilder.build()).thenReturn(upsertQuery); // 当调用build方法时返回Upsert查询对象
    when(connection.prepareStatement(any())).thenReturn(preparedStatement); // 当调用prepareStatement时返回预编译语句

    // Act // 测试执行阶段，调用被测试的方法
    Put put = // 创建一个Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put操作
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
            .textValue("v1", "val2") // 设置文本值
            .build(); // 构建Put操作对象
    boolean ret = jdbcService.put(put, connection); // 调用JdbcService的put方法执行插入或更新

    // Assert // 测试断言阶段，验证方法调用和返回值是否符合预期
    assertThat(ret).isTrue(); // 断言返回值为true，表示操作成功
    verify(operationChecker).check(any(Put.class)); // 验证是否调用了操作检查器检查Put操作
    verify(queryBuilder).upsertInto(any(), any(), any()); // 验证是否调用了查询构建器的upsertInto方法
  }

  @Test // 标记这是一个测试方法
  public void whenPutOperationWithPutIfConditionExecuted_shouldReturnTrueAndCallQueryBuilder() // 测试带PutIf条件的Put操作执行时是否返回true并正确调用了查询构建器
      throws Exception { // 可能抛出异常
    // Arrange // 测试准备阶段，设置模拟对象的行为
    when(queryBuilder.update(any(), any(), any())).thenReturn(updateQueryBuilder); // 当调用update方法时返回更新查询构建器
    when(updateQueryBuilder.set(any())).thenReturn(updateQueryBuilder); // 当调用set方法时返回更新查询构建器
    when(updateQueryBuilder.where(any(), any(), any())).thenReturn(updateQueryBuilder); // 当调用where方法时返回更新查询构建器
    when(updateQueryBuilder.build()).thenReturn(updateQuery); // 当调用build方法时返回更新查询对象
    when(connection.prepareStatement(any())).thenReturn(preparedStatement); // 当调用prepareStatement时返回预编译语句
    when(preparedStatement.executeUpdate()).thenReturn(1); // 当调用executeUpdate时返回1，表示更新了1行

    // Act // 测试执行阶段，调用被测试的方法
    Put put = // 创建一个带PutIf条件的Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put操作
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
            .textValue("v1", "val2") // 设置文本值
            .condition( // 设置条件
                ConditionBuilder.putIf(ConditionBuilder.column("v1").isEqualToText("val2")).build()) // 条件：v1等于val2
            .build(); // 构建Put操作对象
    boolean ret = jdbcService.put(put, connection); // 调用JdbcService的put方法执行条件更新

    // Assert // 测试断言阶段，验证方法调用和返回值是否符合预期
    assertThat(ret).isTrue(); // 断言返回值为true，表示操作成功
    verify(operationChecker).check(any(Put.class)); // 验证是否调用了操作检查器检查Put操作
    verify(queryBuilder).update(any(), any(), any()); // 验证是否调用了查询构建器的update方法
  }

  @Test // 标记这是一个测试方法
  public void whenPutOperationWithPutIfConditionFails_shouldReturnFalseAndCallQueryBuilder() // 测试带PutIf条件的Put操作失败时是否返回false并正确调用了查询构建器
      throws Exception { // 可能抛出异常
    // Arrange // 测试准备阶段，设置模拟对象的行为
    when(queryBuilder.update(any(), any(), any())).thenReturn(updateQueryBuilder); // 当调用update方法时返回更新查询构建器
    when(updateQueryBuilder.set(any())).thenReturn(updateQueryBuilder); // 当调用set方法时返回更新查询构建器
    when(updateQueryBuilder.where(any(), any(), any())).thenReturn(updateQueryBuilder); // 当调用where方法时返回更新查询构建器
    when(updateQueryBuilder.build()).thenReturn(updateQuery); // 当调用build方法时返回更新查询对象
    when(connection.prepareStatement(any())).thenReturn(preparedStatement); // 当调用prepareStatement时返回预编译语句
    when(preparedStatement.executeUpdate()).thenReturn(0); // 当调用executeUpdate时返回0，表示没有更新任何行

    // Act // 测试执行阶段，调用被测试的方法
    Put put = // 创建一个带PutIf条件的Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put操作
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
            .textValue("v1", "val2") // 设置文本值
            .condition( // 设置条件
                ConditionBuilder.putIf(ConditionBuilder.column("v1").isEqualToText("val2")).build()) // 条件：v1等于val2
            .build(); // 构建Put操作对象
    boolean ret = jdbcService.put(put, connection); // 调用JdbcService的put方法执行条件更新

    // Assert // 测试断言阶段，验证方法调用和返回值是否符合预期
    assertThat(ret).isFalse(); // 断言返回值为false，表示操作失败
    verify(operationChecker).check(any(Put.class)); // 验证是否调用了操作检查器检查Put操作
    verify(queryBuilder).update(any(), any(), any()); // 验证是否调用了查询构建器的update方法
  }

  @Test // 标记这是一个测试方法
  public void whenPutOperationWithPutIfExistsConditionExecuted_shouldReturnTrueAndCallQueryBuilder() // 测试带PutIfExists条件的Put操作执行时是否返回true并正确调用了查询构建器
      throws Exception { // 可能抛出异常
    // Arrange // 测试准备阶段，设置模拟对象的行为
    when(queryBuilder.update(any(), any(), any())).thenReturn(updateQueryBuilder); // 当调用update方法时返回更新查询构建器
    when(updateQueryBuilder.set(any())).thenReturn(updateQueryBuilder); // 当调用set方法时返回更新查询构建器
    when(updateQueryBuilder.where(any(), any())).thenReturn(updateQueryBuilder); // 当调用where方法时返回更新查询构建器
    when(updateQueryBuilder.build()).thenReturn(updateQuery); // 当调用build方法时返回更新查询对象
    when(connection.prepareStatement(any())).thenReturn(preparedStatement); // 当调用prepareStatement时返回预编译语句
    when(preparedStatement.executeUpdate()).thenReturn(1); // 当调用executeUpdate时返回1，表示更新了1行

    // Act // 测试执行阶段，调用被测试的方法
    Put put = // 创建一个带PutIfExists条件的Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put操作
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
            .textValue("v1", "val2") // 设置文本值
            .condition(ConditionBuilder.putIfExists()) // 设置条件：记录存在
            .build(); // 构建Put操作对象
    boolean ret = jdbcService.put(put, connection); // 调用JdbcService的put方法执行条件更新

    // Assert // 测试断言阶段，验证方法调用和返回值是否符合预期
    assertThat(ret).isTrue(); // 断言返回值为true，表示操作成功
    verify(operationChecker).check(any(Put.class)); // 验证是否调用了操作检查器检查Put操作
    verify(queryBuilder).update(any(), any(), any()); // 验证是否调用了查询构建器的update方法
  }

  @Test // 标记这是一个测试方法
  public void whenPutOperationWithPutIfExistsConditionFails_shouldReturnFalseAndCallQueryBuilder() // 测试带PutIfExists条件的Put操作失败时是否返回false并正确调用了查询构建器
      throws Exception { // 可能抛出异常
    // Arrange // 测试准备阶段，设置模拟对象的行为
    when(queryBuilder.update(any(), any(), any())).thenReturn(updateQueryBuilder); // 当调用update方法时返回更新查询构建器
    when(updateQueryBuilder.set(any())).thenReturn(updateQueryBuilder); // 当调用set方法时返回更新查询构建器
    when(updateQueryBuilder.where(any(), any())).thenReturn(updateQueryBuilder); // 当调用where方法时返回更新查询构建器
    when(updateQueryBuilder.build()).thenReturn(updateQuery); // 当调用build方法时返回更新查询对象
    when(connection.prepareStatement(any())).thenReturn(preparedStatement); // 当调用prepareStatement时返回预编译语句
    when(preparedStatement.executeUpdate()).thenReturn(0); // 当调用executeUpdate时返回0，表示没有更新任何行

    // Act // 测试执行阶段，调用被测试的方法
    Put put = // 创建一个带PutIfExists条件的Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put操作
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
            .textValue("v1", "val2") // 设置文本值
            .condition(ConditionBuilder.putIfExists()) // 设置条件：记录存在
            .build(); // 构建Put操作对象
    boolean ret = jdbcService.put(put, connection); // 调用JdbcService的put方法执行条件更新

    // Assert // 测试断言阶段，验证方法调用和返回值是否符合预期
    assertThat(ret).isFalse(); // 断言返回值为false，表示操作失败
    verify(operationChecker).check(any(Put.class)); // 验证是否调用了操作检查器检查Put操作
    verify(queryBuilder).update(any(), any(), any()); // 验证是否调用了查询构建器的update方法
  }

  @Test // 标记这是一个测试方法
  public void // 测试带PutIfNotExists条件的Put操作执行时是否返回true并正确调用了查询构建器
      whenPutOperationWithPutIfNotExistsConditionExecuted_shouldReturnTrueAndCallQueryBuilder()
          throws Exception { // 可能抛出异常
    // Arrange // 测试准备阶段，设置模拟对象的行为
    when(queryBuilder.insertInto(any(), any(), any())).thenReturn(insertQueryBuilder); // 当调用insertInto方法时返回插入查询构建器
    when(insertQueryBuilder.values(any(), any(), any())).thenReturn(insertQueryBuilder); // 当调用values方法时返回插入查询构建器
    when(insertQueryBuilder.build()).thenReturn(insertQuery); // 当调用build方法时返回插入查询对象
    when(connection.prepareStatement(any())).thenReturn(preparedStatement); // 当调用prepareStatement时返回预编译语句

    // Act // 测试执行阶段，调用被测试的方法
    Put put = // 创建一个带PutIfNotExists条件的Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put操作
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
            .textValue("v1", "val2") // 设置文本值
            .condition(ConditionBuilder.putIfNotExists()) // 设置条件：记录不存在
            .build(); // 构建Put操作对象
    boolean ret = jdbcService.put(put, connection); // 调用JdbcService的put方法执行条件插入

    // Assert // 测试断言阶段，验证方法调用和返回值是否符合预期
    assertThat(ret).isTrue(); // 断言返回值为true，表示操作成功
    verify(operationChecker).check(any(Put.class)); // 验证是否调用了操作检查器检查Put操作
    verify(queryBuilder).insertInto(any(), any(), any()); // 验证是否调用了查询构建器的insertInto方法
  }

  @Test // 标记这是一个测试方法
  public void // 测试带PutIfNotExists条件的Put操作失败时是否返回false并正确调用了查询构建器
      whenPutOperationWithPutIfNotExistsConditionFails_shouldReturnFalseAndCallQueryBuilder()
          throws Exception { // 可能抛出异常
    // Arrange // 测试准备阶段，设置模拟对象的行为
    when(queryBuilder.insertInto(any(), any(), any())).thenReturn(insertQueryBuilder); // 当调用insertInto方法时返回插入查询构建器
    when(insertQueryBuilder.values(any(), any(), any())).thenReturn(insertQueryBuilder); // 当调用values方法时返回插入查询构建器
    when(insertQueryBuilder.build()).thenReturn(insertQuery); // 当调用build方法时返回插入查询对象
    when(connection.prepareStatement(any())).thenReturn(preparedStatement); // 当调用prepareStatement时返回预编译语句
    when(preparedStatement.executeUpdate()).thenThrow(sqlException); // 当调用executeUpdate时抛出SQL异常
    when(rdbEngine.isDuplicateKeyError(sqlException)).thenReturn(true); // 当调用isDuplicateKeyError时返回true，表示是重复键错误

    // Act // 测试执行阶段，调用被测试的方法
    Put put = // 创建一个带PutIfNotExists条件的Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put操作
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
            .textValue("v1", "val2") // 设置文本值
            .condition(ConditionBuilder.putIfNotExists()) // 设置条件：记录不存在
            .build(); // 构建Put操作对象
    boolean ret = jdbcService.put(put, connection); // 调用JdbcService的put方法执行条件插入

    // Assert // 测试断言阶段，验证方法调用和返回值是否符合预期
    assertThat(ret).isFalse(); // 断言返回值为false，表示操作失败（因为记录已存在）
    verify(operationChecker).check(any(Put.class)); // 验证是否调用了操作检查器检查Put操作
    verify(queryBuilder).insertInto(any(), any(), any()); // 验证是否调用了查询构建器的insertInto方法
  }

  @Test // 标记这是一个测试方法
  public void whenDeleteOperationExecuted_shouldReturnTrueAndCallQueryBuilder() throws Exception { // 测试Delete操作执行时是否返回true并正确调用了查询构建器
    // Arrange // 测试准备阶段，设置模拟对象的行为
    when(queryBuilder.deleteFrom(any(), any(), any())).thenReturn(deleteQueryBuilder); // 当调用deleteFrom方法时返回删除查询构建器
    when(deleteQueryBuilder.where(any(), any())).thenReturn(deleteQueryBuilder); // 当调用where方法时返回删除查询构建器
    when(deleteQueryBuilder.build()).thenReturn(deleteQuery); // 当调用build方法时返回删除查询对象
    when(connection.prepareStatement(any())).thenReturn(preparedStatement); // 当调用prepareStatement时返回预编译语句

    // Act // 测试执行阶段，调用被测试的方法
    Delete delete = // 创建一个Delete操作对象
        Delete.newBuilder() // 使用构建器模式创建Delete操作
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
            .build(); // 构建Delete操作对象
    boolean ret = jdbcService.delete(delete, connection); // 调用JdbcService的delete方法执行删除

    // Assert // 测试断言阶段，验证方法调用和返回值是否符合预期
    assertThat(ret).isTrue(); // 断言返回值为true，表示操作成功
    verify(operationChecker).check(any(Delete.class)); // 验证是否调用了操作检查器检查Delete操作
    verify(queryBuilder).deleteFrom(any(), any(), any()); // 验证是否调用了查询构建器的deleteFrom方法
  }

  @Test // 标记这是一个测试方法
  public void whenDeleteOperationWithDeleteIfConditionExecuted_shouldReturnTrueAndCallQueryBuilder() // 测试带DeleteIf条件的Delete操作执行时是否返回true并正确调用了查询构建器
      throws Exception { // 可能抛出异常
    // Arrange // 测试准备阶段，设置模拟对象的行为
    when(queryBuilder.deleteFrom(any(), any(), any())).thenReturn(deleteQueryBuilder); // 当调用deleteFrom方法时返回删除查询构建器
    when(deleteQueryBuilder.where(any(), any(), any())).thenReturn(deleteQueryBuilder); // 当调用where方法时返回删除查询构建器
    when(deleteQueryBuilder.build()).thenReturn(deleteQuery); // 当调用build方法时返回删除查询对象
    when(connection.prepareStatement(any())).thenReturn(preparedStatement); // 当调用prepareStatement时返回预编译语句
    when(preparedStatement.executeUpdate()).thenReturn(1); // 当调用executeUpdate时返回1，表示删除了1行

    // Act // 测试执行阶段，调用被测试的方法
    Delete delete = // 创建一个带DeleteIf条件的Delete操作对象
        Delete.newBuilder() // 使用构建器模式创建Delete操作
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
            .condition( // 设置条件
                ConditionBuilder.deleteIf(ConditionBuilder.column("v1").isEqualToText("val2"))
                    .build()) // 条件：v1等于val2
            .build(); // 构建Delete操作对象
    boolean ret = jdbcService.delete(delete, connection); // 调用JdbcService的delete方法执行条件删除

    // Assert // 测试断言阶段，验证方法调用和返回值是否符合预期
    assertThat(ret).isTrue(); // 断言返回值为true，表示操作成功
    verify(operationChecker).check(any(Delete.class)); // 验证是否调用了操作检查器检查Delete操作
    verify(queryBuilder).deleteFrom(any(), any(), any()); // 验证是否调用了查询构建器的deleteFrom方法
  }

  @Test // 标记这是一个测试方法
  public void whenDeleteOperationWithDeleteIfConditionFails_shouldReturnFalseAndCallQueryBuilder() // 测试带DeleteIf条件的Delete操作失败时是否返回false并正确调用了查询构建器
      throws Exception { // 可能抛出异常
    // Arrange // 测试准备阶段，设置模拟对象的行为
    when(queryBuilder.deleteFrom(any(), any(), any())).thenReturn(deleteQueryBuilder); // 当调用deleteFrom方法时返回删除查询构建器
    when(deleteQueryBuilder.where(any(), any(), any())).thenReturn(deleteQueryBuilder); // 当调用where方法时返回删除查询构建器
    when(deleteQueryBuilder.build()).thenReturn(deleteQuery); // 当调用build方法时返回删除查询对象
    when(connection.prepareStatement(any())).thenReturn(preparedStatement); // 当调用prepareStatement时返回预编译语句
    when(preparedStatement.executeUpdate()).thenReturn(0); // 当调用executeUpdate时返回0，表示没有删除任何行

    // Act // 测试执行阶段，调用被测试的方法
    Delete delete = // 创建一个带DeleteIf条件的Delete操作对象
        Delete.newBuilder() // 使用构建器模式创建Delete操作
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
            .condition( // 设置条件
                ConditionBuilder.deleteIf(ConditionBuilder.column("v1").isEqualToText("val2"))
                    .build()) // 条件：v1等于val2
            .build(); // 构建Delete操作对象
    boolean ret = jdbcService.delete(delete, connection); // 调用JdbcService的delete方法执行条件删除

    // Assert // 测试断言阶段，验证方法调用和返回值是否符合预期
    assertThat(ret).isFalse(); // 断言返回值为false，表示操作失败
    verify(operationChecker).check(any(Delete.class)); // 验证是否调用了操作检查器检查Delete操作
    verify(queryBuilder).deleteFrom(any(), any(), any()); // 验证是否调用了查询构建器的deleteFrom方法
  }

  @Test // 标记这是一个测试方法
  public void // 测试带DeleteIfExists条件的Delete操作执行时是否返回true并正确调用了查询构建器
      whenDeleteOperationWithDeleteIfExistsConditionExecuted_shouldReturnTrueAndCallQueryBuilder()
          throws Exception { // 可能抛出异常
    // Arrange // 测试准备阶段，设置模拟对象的行为
    when(queryBuilder.deleteFrom(any(), any(), any())).thenReturn(deleteQueryBuilder); // 当调用deleteFrom方法时返回删除查询构建器
    when(deleteQueryBuilder.where(any(), any())).thenReturn(deleteQueryBuilder); // 当调用where方法时返回删除查询构建器
    when(deleteQueryBuilder.build()).thenReturn(deleteQuery); // 当调用build方法时返回删除查询对象
    when(connection.prepareStatement(any())).thenReturn(preparedStatement); // 当调用prepareStatement时返回预编译语句
    when(preparedStatement.executeUpdate()).thenReturn(1); // 当调用executeUpdate时返回1，表示删除了1行

    // Act // 测试执行阶段，调用被测试的方法
    Delete delete = // 创建一个带DeleteIfExists条件的Delete操作对象
        Delete.newBuilder() // 使用构建器模式创建Delete操作
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
            .condition(ConditionBuilder.deleteIfExists()) // 设置条件：记录存在
            .build(); // 构建Delete操作对象
    boolean ret = jdbcService.delete(delete, connection); // 调用JdbcService的delete方法执行条件删除

    // Assert // 测试断言阶段，验证方法调用和返回值是否符合预期
    assertThat(ret).isTrue(); // 断言返回值为true，表示操作成功
    verify(operationChecker).check(any(Delete.class)); // 验证是否调用了操作检查器检查Delete操作
    verify(queryBuilder).deleteFrom(any(), any(), any()); // 验证是否调用了查询构建器的deleteFrom方法
  }

  @Test // 标记这是一个测试方法
  public void // 测试带DeleteIfExists条件的Delete操作失败时是否返回false并正确调用了查询构建器
      whenDeleteOperationWithDeleteIfExistsConditionFails_shouldReturnFalseAndCallQueryBuilder()
          throws Exception { // 可能抛出异常
    // Arrange // 测试准备阶段，设置模拟对象的行为
    when(queryBuilder.deleteFrom(any(), any(), any())).thenReturn(deleteQueryBuilder); // 当调用deleteFrom方法时返回删除查询构建器
    when(deleteQueryBuilder.where(any(), any())).thenReturn(deleteQueryBuilder); // 当调用where方法时返回删除查询构建器
    when(deleteQueryBuilder.build()).thenReturn(deleteQuery); // 当调用build方法时返回删除查询对象
    when(connection.prepareStatement(any())).thenReturn(preparedStatement); // 当调用prepareStatement时返回预编译语句
    when(preparedStatement.executeUpdate()).thenReturn(0); // 当调用executeUpdate时返回0，表示没有删除任何行

    // Act // 测试执行阶段，调用被测试的方法
    Delete delete = // 创建一个带DeleteIfExists条件的Delete操作对象
        Delete.newBuilder() // 使用构建器模式创建Delete操作
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
            .condition(ConditionBuilder.deleteIfExists()) // 设置条件：记录存在
            .build(); // 构建Delete操作对象
    boolean ret = jdbcService.delete(delete, connection); // 调用JdbcService的delete方法执行条件删除

    // Assert // 测试断言阶段，验证方法调用和返回值是否符合预期
    assertThat(ret).isFalse(); // 断言返回值为false，表示操作失败
    verify(operationChecker).check(any(Delete.class)); // 验证是否调用了操作检查器检查Delete操作
    verify(queryBuilder).deleteFrom(any(), any(), any()); // 验证是否调用了查询构建器的deleteFrom方法
  }

  @Test // 标记这是一个测试方法
  public void whenMutateOperationExecuted_shouldReturnTrueAndCallQueryBuilder() throws Exception { // 测试Mutate操作执行时是否返回true并正确调用了查询构建器
    // Arrange // 测试准备阶段，设置模拟对象的行为
    when(connection.prepareStatement(any())).thenReturn(preparedStatement); // 当调用prepareStatement时返回预编译语句

    when(queryBuilder.upsertInto(any(), any(), any())).thenReturn(upsertQueryBuilder); // 当调用upsertInto方法时返回Upsert查询构建器
    when(upsertQueryBuilder.values(any(), any(), any())).thenReturn(upsertQueryBuilder); // 当调用values方法时返回Upsert查询构建器
    when(upsertQueryBuilder.build()).thenReturn(upsertQuery); // 当调用build方法时返回Upsert查询对象

    when(queryBuilder.deleteFrom(any(), any(), any())).thenReturn(deleteQueryBuilder); // 当调用deleteFrom方法时返回删除查询构建器
    when(deleteQueryBuilder.where(any(), any())).thenReturn(deleteQueryBuilder); // 当调用where方法时返回删除查询构建器
    when(deleteQueryBuilder.build()).thenReturn(deleteQuery); // 当调用build方法时返回删除查询对象

    // Act // 测试执行阶段，调用被测试的方法
    Put put = // 创建一个Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put操作
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
            .textValue("v1", "val2") // 设置文本值
            .build(); // 构建Put操作对象
    Delete delete = // 创建一个Delete操作对象
        Delete.newBuilder() // 使用构建器模式创建Delete操作
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
            .build(); // 构建Delete操作对象
    boolean ret = jdbcService.mutate(Arrays.asList(put, delete), connection); // 调用JdbcService的mutate方法执行批量操作

    // Assert // 测试断言阶段，验证方法调用和返回值是否符合预期
    assertThat(ret).isTrue(); // 断言返回值为true，表示操作成功
    verify(operationChecker).check(anyList()); // 验证是否调用了操作检查器检查操作列表
    verify(queryBuilder).upsertInto(any(), any(), any()); // 验证是否调用了查询构建器的upsertInto方法
    verify(queryBuilder).deleteFrom(any(), any(), any()); // 验证是否调用了查询构建器的deleteFrom方法
  }
}