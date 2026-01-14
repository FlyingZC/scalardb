package com.scalar.db.storage.jdbc; // 定义包名，表示该类属于JDBC存储模块

import static org.assertj.core.api.Assertions.assertThat; // 静态导入AssertJ断言库，用于断言测试结果
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 静态导入AssertJ异常断言方法，用于验证异常抛出
import static org.mockito.ArgumentMatchers.any; // 静态导入Mockito匹配器，用于匹配任意参数
import static org.mockito.ArgumentMatchers.anyBoolean; // 静态导入Mockito布尔匹配器，用于匹配任意布尔值参数
import static org.mockito.Mockito.doThrow; // 静态导入Mockito方法，用于模拟抛出异常
import static org.mockito.Mockito.never; // 静态导入Mockito验证方法，用于验证方法从未被调用
import static org.mockito.Mockito.verify; // 静态导入Mockito验证方法，用于验证方法调用
import static org.mockito.Mockito.when; // 静态导入Mockito方法，用于模拟方法返回值

import com.scalar.db.api.ConditionBuilder; // 导入条件构建器，用于构建条件表达式
import com.scalar.db.api.Consistency; // 导入一致性级别枚举
import com.scalar.db.api.Delete; // 导入删除操作类
import com.scalar.db.api.Get; // 导入获取操作类
import com.scalar.db.api.Mutation; // 导入变更操作接口
import com.scalar.db.api.Put; // 导入插入/更新操作类
import com.scalar.db.api.Scan; // 导入扫描操作类
import com.scalar.db.api.Scanner; // 导入扫描器接口，用于遍历扫描结果
import com.scalar.db.api.TableMetadata; // 导入表元数据类
import com.scalar.db.api.VirtualTableInfo; // 导入虚拟表信息类
import com.scalar.db.api.VirtualTableJoinType; // 导入虚拟表连接类型枚举
import com.scalar.db.common.TableMetadataManager; // 导入表元数据管理器
import com.scalar.db.common.VirtualTableInfoManager; // 导入虚拟表信息管理器
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常
import com.scalar.db.exception.storage.NoMutationException; // 导入无变更异常
import com.scalar.db.exception.storage.RetriableExecutionException; // 导入可重试执行异常
import com.scalar.db.io.DataType; // 导入数据类型枚举
import com.scalar.db.io.Key; // 导入键类，用于表示主键
import java.io.IOException; // 导入IO异常类
import java.sql.Connection; // 导入JDBC连接接口
import java.sql.PreparedStatement; // 导入JDBC预编译语句接口
import java.sql.ResultSet; // 导入JDBC结果集接口
import java.sql.SQLException; // 导入SQL异常类
import java.util.Arrays; // 导入数组工具类
import java.util.HashMap; // 导入哈希映射类
import java.util.List; // 导入列表接口
import java.util.Map; // 导入映射接口
import org.apache.commons.dbcp2.BasicDataSource; // 导入Apache DBCP2基础数据源
import org.junit.jupiter.api.BeforeEach; // 导入JUnit 5BeforeEach注解，用于在每个测试方法前执行初始化
import org.junit.jupiter.api.Test; // 导入JUnit 5 Test注解，用于标记测试方法
import org.mockito.ArgumentCaptor; // 导入Mockito参数捕获器，用于捕获方法调用参数
import org.mockito.Mock; // 导入Mockito Mock注解，用于创建模拟对象
import org.mockito.MockitoAnnotations; // 导入Mockito注解初始化类

public class JdbcDatabaseTest { // JdbcDatabase测试类，用于测试JDBC数据库操作的各种场景

  private static final String NAMESPACE = "ns"; // 定义测试用的命名空间常量
  private static final String TABLE = "tbl"; // 定义测试用的表名常量

  @Mock private DatabaseConfig databaseConfig; // 模拟数据库配置对象
  @Mock private BasicDataSource dataSource; // 模拟基础数据源对象
  @Mock private BasicDataSource tableMetadataDataSource; // 模拟表元数据数据源对象
  @Mock private TableMetadataManager tableMetadataManager; // 模拟表元数据管理器对象
  @Mock private VirtualTableInfoManager virtualTableInfoManager; // 模拟虚拟表信息管理器对象
  @Mock private JdbcService jdbcService; // 模拟JDBC服务对象

  @Mock private ResultInterpreter resultInterpreter; // 模拟结果解释器对象
  @Mock private Connection connection; // 模拟数据库连接对象
  @Mock private PreparedStatement preparedStatement; // 模拟预编译语句对象
  @Mock private ResultSet resultSet; // 模拟结果集对象
  @Mock private SQLException sqlException; // 模拟SQL异常对象

  private JdbcDatabase jdbcDatabase; // 被测试的JdbcDatabase实例

  @BeforeEach // 在每个测试方法执行前运行此方法
  public void setUp() throws Exception { // 测试初始化方法，用于设置测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化所有Mock注解标记的对象

    // Arrange // 准备阶段注释
    when(dataSource.getConnection()).thenReturn(connection); // 模拟数据源返回数据库连接

    jdbcDatabase = // 创建JdbcDatabase实例
        new JdbcDatabase( // 调用JdbcDatabase构造函数
            databaseConfig, // 传入数据库配置
            RdbEngine.createRdbEngineStrategy(RdbEngine.POSTGRESQL), // 创建PostgreSQL数据库引擎策略
            dataSource, // 传入数据源
            tableMetadataDataSource, // 传入表元数据数据源
            tableMetadataManager, // 传入表元数据管理器
            virtualTableInfoManager, // 传入虚拟表信息管理器
            jdbcService); // 传入JDBC服务
  }

  @Test // 标记为测试方法
  public void whenGetOperationExecuted_shouldCallJdbcService() throws Exception { // 测试Get操作执行时应该调用JdbcService
    // Arrange // 准备阶段注释

    // Act // 执行阶段注释
    Get get = // 创建Get操作对象
        Get.newBuilder() // 使用构建器模式开始构建
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("p1", "val")) // 设置分区键
            .build(); // 构建Get对象
    jdbcDatabase.get(get); // 执行Get操作

    // Assert // 验证阶段注释
    verify(connection).setReadOnly(true); // 验证连接被设置为只读模式
    verify(jdbcService).get(any(), any()); // 验证JdbcService的get方法被调用
    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void // 测试方法名称
      whenGetOperationExecutedAndJdbcServiceThrowsSQLException_shouldThrowExecutionException() // 测试Get操作执行且JdbcService抛出SQLException时应抛出ExecutionException
          throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段注释
    when(jdbcService.get(any(), any())).thenThrow(sqlException); // 模拟JdbcService的get方法抛出SQL异常

    // Act Assert // 执行并验证阶段注释
    assertThatThrownBy( // 断言会抛出异常
            () -> { // Lambda表达式
              Get get = // 创建Get操作对象
                  Get.newBuilder() // 使用构建器模式
                      .namespace(NAMESPACE) // 设置命名空间
                      .table(TABLE) // 设置表名
                      .partitionKey(Key.ofText("p1", "val")) // 设置分区键
                      .build(); // 构建Get对象
              jdbcDatabase.get(get); // 执行Get操作
            })
        .isInstanceOf(ExecutionException.class) // 验证抛出的是ExecutionException
        .hasCause(sqlException); // 验证异常原因是SQL异常
    verify(connection).setReadOnly(true); // 验证连接被设置为只读
    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void whenScanOperationExecutedAndScannerClosed_shouldCallJdbcService() throws Exception { // 测试Scan操作执行且Scanner关闭时应调用JdbcService
    // Arrange // 准备阶段注释
    when(jdbcService.getScanner(any(), any())) // 模拟JdbcService的getScanner方法
        .thenReturn( // 返回扫描器
            new ScannerImpl(resultInterpreter, connection, preparedStatement, resultSet, true)); // 创建ScannerImpl实例

    // Act // 执行阶段注释
    Scan scan = // 创建Scan操作对象
        Scan.newBuilder() // 使用构建器模式
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("p1", "val")) // 设置分区键
            .build(); // 构建Scan对象
    Scanner scanner = jdbcDatabase.scan(scan); // 执行Scan操作获取扫描器
    scanner.close(); // 关闭扫描器

    // Assert // 验证阶段注释
    verify(connection).setAutoCommit(false); // 验证自动提交被设置为false
    verify(connection).setReadOnly(true); // 验证连接被设置为只读
    verify(jdbcService).getScanner(any(), any()); // 验证JdbcService的getScanner方法被调用
    verify(connection).commit(); // 验证事务被提交
    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void // 测试方法名称
      whenScanOperationExecutedAndJdbcServiceThrowsSQLException_shouldThrowExecutionException() // 测试Scan操作执行且JdbcService抛出SQLException时应抛出ExecutionException
          throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段注释
    when(jdbcService.getScanner(any(), any())).thenThrow(sqlException); // 模拟JdbcService的getScanner方法抛出SQL异常

    // Act Assert // 执行并验证阶段注释
    assertThatThrownBy( // 断言会抛出异常
            () -> { // Lambda表达式
              Scan scan = // 创建Scan操作对象
                  Scan.newBuilder() // 使用构建器模式
                      .namespace(NAMESPACE) // 设置命名空间
                      .table(TABLE) // 设置表名
                      .partitionKey(Key.ofText("p1", "val")) // 设置分区键
                      .build(); // 构建Scan对象
              jdbcDatabase.scan(scan); // 执行Scan操作
            })
        .isInstanceOf(ExecutionException.class) // 验证抛出的是ExecutionException
        .hasCause(sqlException); // 验证异常原因是SQL异常
    verify(connection).setAutoCommit(false); // 验证自动提交被设置为false
    verify(connection).setReadOnly(true); // 验证连接被设置为只读
    verify(connection).rollback(); // 验证事务被回滚
    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void // 测试方法名称
      whenScanOperationExecutedAndJdbcServiceThrowsIllegalArgumentException_shouldCloseConnectionAndThrowIllegalArgumentException() // 测试Scan操作执行且JdbcService抛出IllegalArgumentException时应关闭连接并抛出IllegalArgumentException
          throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段注释
    Exception cause = new IllegalArgumentException("Table not found"); // 创建表未找到异常
    // Simulate the table not found scenario. // 模拟表未找到场景
    when(jdbcService.getScanner(any(), any())).thenThrow(cause); // 模拟JdbcService的getScanner方法抛出异常

    // Act Assert // 执行并验证阶段注释
    assertThatThrownBy( // 断言会抛出异常
            () -> { // Lambda表达式
              Scan scan = // 创建Scan操作对象
                  Scan.newBuilder() // 使用构建器模式
                      .namespace(NAMESPACE) // 设置命名空间
                      .table(TABLE) // 设置表名
                      .partitionKey(Key.ofText("p1", "val")) // 设置分区键
                      .build(); // 构建Scan对象
              jdbcDatabase.scan(scan); // 执行Scan操作
            })
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的是IllegalArgumentException
    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void // 测试方法名称
      whenScanOperationExecutedAndScannerClosed_SQLExceptionThrownByConnectionCommit_shouldThrowIOException() // 测试Scan操作执行且Scanner关闭时Connection提交抛出SQLException应抛出IOException
          throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段注释
    when(jdbcService.getScanner(any(), any())) // 模拟JdbcService的getScanner方法
        .thenReturn( // 返回扫描器
            new ScannerImpl(resultInterpreter, connection, preparedStatement, resultSet, true)); // 创建ScannerImpl实例
    doThrow(sqlException).when(connection).commit(); // 模拟连接提交时抛出SQL异常

    // Act // 执行阶段注释
    Scan scan = // 创建Scan操作对象
        Scan.newBuilder() // 使用构建器模式
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("p1", "val")) // 设置分区键
            .build(); // 构建Scan对象
    Scanner scanner = jdbcDatabase.scan(scan); // 执行Scan操作获取扫描器
    assertThatThrownBy(scanner::close).isInstanceOf(IOException.class).hasCause(sqlException); // 验证关闭扫描器时抛出IOException，原因是SQL异常

    // Assert // 验证阶段注释
    verify(connection).setAutoCommit(false); // 验证自动提交被设置为false
    verify(connection).setReadOnly(true); // 验证连接被设置为只读
    verify(jdbcService).getScanner(any(), any()); // 验证JdbcService的getScanner方法被调用
    verify(connection).commit(); // 验证连接提交被调用
    verify(connection).rollback(); // 验证连接回滚被调用
    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void whenPutOperationExecuted_shouldCallJdbcService() throws Exception { // 测试Put操作执行时应调用JdbcService
    // Arrange // 准备阶段注释
    when(jdbcService.put(any(), any())).thenReturn(true); // 模拟JdbcService的put方法返回true

    // Act // 执行阶段注释
    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
            .textValue("v1", "val2") // 设置文本列值
            .build(); // 构建Put对象
    jdbcDatabase.put(put); // 执行Put操作

    // Assert // 验证阶段注释
    verify(jdbcService).put(any(), any()); // 验证JdbcService的put方法被调用
    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void // 测试方法名称
      whenPutOperationWithConditionExecutedAndJdbcServiceReturnsFalse_shouldThrowNoMutationException() // 测试带条件的Put操作执行且JdbcService返回false时应抛出NoMutationException
          throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段注释
    when(jdbcService.put(any(), any())).thenReturn(false); // 模拟JdbcService的put方法返回false

    // Act Assert // 执行并验证阶段注释
    assertThatThrownBy( // 断言会抛出异常
            () -> { // Lambda表达式
              Put put = // 创建Put操作对象
                  Put.newBuilder() // 使用构建器模式
                      .namespace(NAMESPACE) // 设置命名空间
                      .table(TABLE) // 设置表名
                      .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
                      .textValue("v1", "val2") // 设置文本列值
                      .condition(ConditionBuilder.putIfNotExists()) // 设置条件为不存在时插入
                      .build(); // 构建Put对象
              jdbcDatabase.put(put); // 执行Put操作
            })
        .isInstanceOf(NoMutationException.class); // 验证抛出的是NoMutationException
    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void // 测试方法名称
      whenPutOperationExecutedAndJdbcServiceThrowsSQLException_shouldThrowExecutionException() // 测试Put操作执行且JdbcService抛出SQLException时应抛出ExecutionException
          throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段注释
    when(jdbcService.put(any(), any())).thenThrow(sqlException); // 模拟JdbcService的put方法抛出SQL异常

    // Act Assert // 执行并验证阶段注释
    assertThatThrownBy( // 断言会抛出异常
            () -> { // Lambda表达式
              Put put = // 创建Put操作对象
                  Put.newBuilder() // 使用构建器模式
                      .namespace(NAMESPACE) // 设置命名空间
                      .table(TABLE) // 设置表名
                      .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
                      .textValue("v1", "val2") // 设置文本列值
                      .build(); // 构建Put对象
              jdbcDatabase.put(put); // 执行Put操作
            })
        .isInstanceOf(ExecutionException.class) // 验证抛出的是ExecutionException
        .hasCause(sqlException); // 验证异常原因是SQL异常
    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void whenDeleteOperationExecuted_shouldCallJdbcService() throws Exception { // 测试Delete操作执行时应调用JdbcService
    // Arrange // 准备阶段注释
    when(jdbcService.delete(any(), any())).thenReturn(true); // 模拟JdbcService的delete方法返回true

    // Act // 执行阶段注释
    Delete delete = // 创建Delete操作对象
        Delete.newBuilder() // 使用构建器模式
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
            .build(); // 构建Delete对象
    jdbcDatabase.delete(delete); // 执行Delete操作

    // Assert // 验证阶段注释
    verify(jdbcService).delete(any(), any()); // 验证JdbcService的delete方法被调用
    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void // 测试方法名称
      whenDeleteOperationWithConditionExecutedAndJdbcServiceReturnsFalse_shouldThrowNoMutationException() // 测试带条件的Delete操作执行且JdbcService返回false时应抛出NoMutationException
          throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段注释
    when(jdbcService.delete(any(), any())).thenReturn(false); // 模拟JdbcService的delete方法返回false

    // Act Assert // 执行并验证阶段注释
    assertThatThrownBy( // 断言会抛出异常
            () -> { // Lambda表达式
              Delete delete = // 创建Delete操作对象
                  Delete.newBuilder() // 使用构建器模式
                      .namespace(NAMESPACE) // 设置命名空间
                      .table(TABLE) // 设置表名
                      .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
                      .condition(ConditionBuilder.deleteIfExists()) // 设置条件为存在时删除
                      .build(); // 构建Delete对象
              jdbcDatabase.delete(delete); // 执行Delete操作
            })
        .isInstanceOf(NoMutationException.class); // 验证抛出的是NoMutationException
    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void // 测试方法名称
      whenDeleteOperationExecutedAndJdbcServiceThrowsSQLException_shouldThrowExecutionException() // 测试Delete操作执行且JdbcService抛出SQLException时应抛出ExecutionException
          throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段注释
    when(jdbcService.delete(any(), any())).thenThrow(sqlException); // 模拟JdbcService的delete方法抛出SQL异常

    // Act Assert // 执行并验证阶段注释
    assertThatThrownBy( // 断言会抛出异常
            () -> { // Lambda表达式
              Delete delete = // 创建Delete操作对象
                  Delete.newBuilder() // 使用构建器模式
                      .namespace(NAMESPACE) // 设置命名空间
                      .table(TABLE) // 设置表名
                      .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
                      .build(); // 构建Delete对象
              jdbcDatabase.delete(delete); // 执行Delete操作
            })
        .isInstanceOf(ExecutionException.class) // 验证抛出的是ExecutionException
        .hasCause(sqlException); // 验证异常原因是SQL异常
    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void whenMutateOperationExecuted_shouldCallJdbcService() throws Exception { // 测试Mutate操作执行时应调用JdbcService
    // Arrange // 准备阶段注释
    when(jdbcService.mutate(any(), any())).thenReturn(true); // 模拟JdbcService的mutate方法返回true

    // Act // 执行阶段注释
    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
            .textValue("v1", "val2") // 设置文本列值
            .build(); // 构建Put对象
    Delete delete = // 创建Delete操作对象
        Delete.newBuilder() // 使用构建器模式
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
            .build(); // 构建Delete对象
    jdbcDatabase.mutate(Arrays.asList(put, delete)); // 执行Mutate操作，传入Put和Delete列表

    // Assert // 验证阶段注释
    verify(connection).setAutoCommit(false); // 验证自动提交被设置为false
    verify(jdbcService).mutate(any(), any()); // 验证JdbcService的mutate方法被调用
    verify(connection).commit(); // 验证事务被提交
    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void // 测试方法名称
      whenMutateOperationWithConditionExecutedAndJdbcServiceReturnsFalse_shouldThrowNoMutationException() // 测试带条件的Mutate操作执行且JdbcService返回false时应抛出NoMutationException
          throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段注释
    when(jdbcService.mutate(any(), any())).thenReturn(false); // 模拟JdbcService的mutate方法返回false

    // Act Assert // 执行并验证阶段注释
    assertThatThrownBy( // 断言会抛出异常
            () -> { // Lambda表达式
              Put put = // 创建Put操作对象
                  Put.newBuilder() // 使用构建器模式
                      .namespace(NAMESPACE) // 设置命名空间
                      .table(TABLE) // 设置表名
                      .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
                      .textValue("v1", "val2") // 设置文本列值
                      .condition(ConditionBuilder.putIfNotExists()) // 设置条件为不存在时插入
                      .build(); // 构建Put对象
              Delete delete = // 创建Delete操作对象
                  Delete.newBuilder() // 使用构建器模式
                      .namespace(NAMESPACE) // 设置命名空间
                      .table(TABLE) // 设置表名
                      .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
                      .condition(ConditionBuilder.deleteIfExists()) // 设置条件为存在时删除
                      .build(); // 构建Delete对象
              jdbcDatabase.mutate(Arrays.asList(put, delete)); // 执行Mutate操作
            })
        .isInstanceOf(NoMutationException.class); // 验证抛出的是NoMutationException
    verify(connection).setAutoCommit(false); // 验证自动提交被设置为false
    verify(jdbcService).mutate(any(), any()); // 验证JdbcService的mutate方法被调用
    verify(connection).rollback(); // 验证事务被回滚
    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void // 测试方法名称
      whenMutateOperationExecutedAndJdbcServiceThrowsSQLException_shouldThrowExecutionException() // 测试Mutate操作执行且JdbcService抛出SQLException时应抛出ExecutionException
          throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段注释
    when(jdbcService.mutate(any(), any())).thenThrow(sqlException); // 模拟JdbcService的mutate方法抛出SQL异常

    // Act Assert // 执行并验证阶段注释
    assertThatThrownBy( // 断言会抛出异常
            () -> { // Lambda表达式
              Put put = // 创建Put操作对象
                  Put.newBuilder() // 使用构建器模式
                      .namespace(NAMESPACE) // 设置命名空间
                      .table(TABLE) // 设置表名
                      .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
                      .textValue("v1", "val2") // 设置文本列值
                      .build(); // 构建Put对象
              Delete delete = // 创建Delete操作对象
                  Delete.newBuilder() // 使用构建器模式
                      .namespace(NAMESPACE) // 设置命名空间
                      .table(TABLE) // 设置表名
                      .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
                      .build(); // 构建Delete对象
              jdbcDatabase.mutate(Arrays.asList(put, delete)); // 执行Mutate操作
            })
        .isInstanceOf(ExecutionException.class) // 验证抛出的是ExecutionException
        .hasCause(sqlException); // 验证异常原因是SQL异常
    verify(connection).setAutoCommit(false); // 验证自动提交被设置为false
    verify(jdbcService).mutate(any(), any()); // 验证JdbcService的mutate方法被调用
    verify(connection).rollback(); // 验证事务被回滚
    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void mutate_withConflictError_shouldThrowRetriableExecutionException() // 测试Mutate操作遇到冲突错误时应抛出RetriableExecutionException
      throws SQLException, ExecutionException { // 声明可能抛出异常
    // Arrange // 准备阶段注释
    when(jdbcService.mutate(any(), any())).thenThrow(sqlException); // 模拟JdbcService的mutate方法抛出SQL异常
    when(sqlException.getSQLState()).thenReturn("40001"); // 模拟SQL异常状态码为40001（序列化失败）

    // Act Assert // 执行并验证阶段注释
    assertThatThrownBy( // 断言会抛出异常
            () -> { // Lambda表达式
              Put put = // 创建Put操作对象
                  Put.newBuilder() // 使用构建器模式
                      .namespace(NAMESPACE) // 设置命名空间
                      .table(TABLE) // 设置表名
                      .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
                      .textValue("v1", "val2") // 设置文本列值
                      .build(); // 构建Put对象
              Delete delete = // 创建Delete操作对象
                  Delete.newBuilder() // 使用构建器模式
                      .namespace(NAMESPACE) // 设置命名空间
                      .table(TABLE) // 设置表名
                      .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
                      .build(); // 构建Delete对象
              jdbcDatabase.mutate(Arrays.asList(put, delete)); // 执行Mutate操作
            })
        .isInstanceOf(RetriableExecutionException.class) // 验证抛出的是RetriableExecutionException
        .hasCause(sqlException); // 验证异常原因是SQL异常
    verify(connection).setAutoCommit(false); // 验证自动提交被设置为false
    verify(jdbcService).mutate(any(), any()); // 验证JdbcService的mutate方法被调用
    verify(connection).rollback(); // 验证事务被回滚
    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void mutate_WhenSettingAutoCommitFails_ShouldThrowExceptionAndCloseConnection() // 测试Mutate操作设置自动提交失败时应抛出异常并关闭连接
      throws SQLException, ExecutionException { // 声明可能抛出异常
    // Arrange // 准备阶段注释
    Exception exception = new RuntimeException("Failed to set auto-commit"); // 创建自动提交失败异常
    doThrow(exception).when(connection).setAutoCommit(anyBoolean()); // 模拟设置自动提交时抛出异常

    // Act Assert // 执行并验证阶段注释
    assertThatThrownBy( // 断言会抛出异常
            () -> { // Lambda表达式
              Put put = // 创建Put操作对象
                  Put.newBuilder() // 使用构建器模式
                      .namespace(NAMESPACE) // 设置命名空间
                      .table(TABLE) // 设置表名
                      .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
                      .textValue("v1", "val2") // 设置文本列值
                      .build(); // 构建Put对象
              Delete delete = // 创建Delete操作对象
                  Delete.newBuilder() // 使用构建器模式
                      .namespace(NAMESPACE) // 设置命名空间
                      .table(TABLE) // 设置表名
                      .partitionKey(Key.ofText("p1", "val1")) // 设置分区键
                      .build(); // 构建Delete对象
              jdbcDatabase.mutate(Arrays.asList(put, delete)); // 执行Mutate操作
            })
        .isEqualTo(exception); // 验证抛出的异常是预期的异常
    verify(connection).setAutoCommit(false); // 验证设置自动提交被调用
    verify(jdbcService, never()).mutate(any(), any()); // 验证JdbcService的mutate方法从未被调用
    verify(connection, never()).rollback(); // 验证回滚从未被调用
    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void // 测试方法名称
      put_ForVirtualTableWithInnerJoin_ShouldDivideIntoSourceTablesAndCallJdbcServiceWithBothPuts() // 测试对内连接虚拟表执行Put操作时应拆分为源表并调用JdbcService执行两个Put操作
          throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段注释
    VirtualTableInfo virtualTableInfo = createVirtualTableInfo(VirtualTableJoinType.INNER); // 创建内连接虚拟表信息
    when(virtualTableInfoManager.getVirtualTableInfo(NAMESPACE, TABLE)) // 模拟获取虚拟表信息
        .thenReturn(virtualTableInfo); // 返回虚拟表信息
    when(tableMetadataManager.getTableMetadata("left_ns", "left_table")) // 模拟获取左表元数据
        .thenReturn(createLeftSourceTableMetadata()); // 返回左源表元数据
    when(tableMetadataManager.getTableMetadata("right_ns", "right_table")) // 模拟获取右表元数据
        .thenReturn(createRightSourceTableMetadata()); // 返回右源表元数据
    when(jdbcService.mutate(any(), any())).thenReturn(true); // 模拟JdbcService的mutate方法返回true

    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .textValue("left_col1", "left_val1") // 设置左表列值
            .intValue("left_col2", 100) // 设置左表列值
            .textValue("right_col1", "right_val1") // 设置右表列值
            .intValue("right_col2", 200) // 设置右表列值
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建Put对象

    // Act // 执行阶段注释
    jdbcDatabase.put(put); // 执行Put操作

    // Assert // 验证阶段注释
    Put expectedLeftPut = // 创建期望的左表Put对象
        Put.newBuilder() // 使用构建器模式
            .namespace("left_ns") // 设置左表命名空间
            .table("left_table") // 设置左表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .textValue("left_col1", "left_val1") // 设置左表列值
            .intValue("left_col2", 100) // 设置左表列值
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建期望的左表Put对象

    Put expectedRightPut = // 创建期望的右表Put对象
        Put.newBuilder() // 使用构建器模式
            .namespace("right_ns") // 设置右表命名空间
            .table("right_table") // 设置右表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .textValue("right_col1", "right_val1") // 设置右表列值
            .intValue("right_col2", 200) // 设置右表列值
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建期望的右表Put对象

    @SuppressWarnings("unchecked") // 抑制类型转换警告
    ArgumentCaptor<List<Mutation>> mutationsCaptor = ArgumentCaptor.forClass(List.class); // 创建参数捕获器，用于捕获Mutation列表
    verify(jdbcService).mutate(mutationsCaptor.capture(), any()); // 验证JdbcService的mutate方法被调用，并捕获参数

    List<Mutation> mutations = mutationsCaptor.getValue(); // 获取捕获的参数值
    assertThat(mutations).hasSize(2); // 验证变更操作列表大小为2
    assertThat(mutations.get(0)).isEqualTo(expectedLeftPut); // 验证第一个变更操作等于期望的左表Put
    assertThat(mutations.get(1)).isEqualTo(expectedRightPut); // 验证第二个变更操作等于期望的右表Put

    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void // 测试方法名称
      put_ForVirtualTableWithPutIfExistsAndInnerJoin_ShouldApplyConditionToBothSourceTables() // 测试对内连接虚拟表执行带PutIfExists条件的Put操作时应将条件应用到两个源表
          throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段注释
    VirtualTableInfo virtualTableInfo = createVirtualTableInfo(VirtualTableJoinType.INNER); // 创建内连接虚拟表信息
    when(virtualTableInfoManager.getVirtualTableInfo(NAMESPACE, TABLE)) // 模拟获取虚拟表信息
        .thenReturn(virtualTableInfo); // 返回虚拟表信息
    when(tableMetadataManager.getTableMetadata("left_ns", "left_table")) // 模拟获取左表元数据
        .thenReturn(createLeftSourceTableMetadata()); // 返回左源表元数据
    when(tableMetadataManager.getTableMetadata("right_ns", "right_table")) // 模拟获取右表元数据
        .thenReturn(createRightSourceTableMetadata()); // 返回右源表元数据
    when(jdbcService.mutate(any(), any())).thenReturn(true); // 模拟JdbcService的mutate方法返回true

    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .textValue("left_col1", "left_val1") // 设置左表列值
            .textValue("right_col1", "right_val1") // 设置右表列值
            .condition(ConditionBuilder.putIfExists()) // 设置条件为存在时更新
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建Put对象

    // Act // 执行阶段注释
    jdbcDatabase.put(put); // 执行Put操作

    // Assert // 验证阶段注释
    Put expectedLeftPut = // 创建期望的左表Put对象
        Put.newBuilder() // 使用构建器模式
            .namespace("left_ns") // 设置左表命名空间
            .table("left_table") // 设置左表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .textValue("left_col1", "left_val1") // 设置左表列值
            .condition(ConditionBuilder.putIfExists()) // 设置条件为存在时更新
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建期望的左表Put对象

    Put expectedRightPut = // 创建期望的右表Put对象
        Put.newBuilder() // 使用构建器模式
            .namespace("right_ns") // 设置右表命名空间
            .table("right_table") // 设置右表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .textValue("right_col1", "right_val1") // 设置右表列值
            .condition(ConditionBuilder.putIfExists()) // 设置条件为存在时更新
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建期望的右表Put对象

    @SuppressWarnings("unchecked") // 抑制类型转换警告
    ArgumentCaptor<List<Mutation>> mutationsCaptor = ArgumentCaptor.forClass(List.class); // 创建参数捕获器
    verify(jdbcService).mutate(mutationsCaptor.capture(), any()); // 验证JdbcService的mutate方法被调用并捕获参数

    List<Mutation> mutations = mutationsCaptor.getValue(); // 获取捕获的参数值
    assertThat(mutations).hasSize(2); // 验证变更操作列表大小为2
    assertThat(mutations.get(0)).isEqualTo(expectedLeftPut); // 验证第一个变更操作等于期望的左表Put
    assertThat(mutations.get(1)).isEqualTo(expectedRightPut); // 验证第二个变更操作等于期望的右表Put

    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void // 测试方法名称
      put_ForVirtualTableWithPutIfExistsAndLeftOuterJoin_ShouldApplyConditionToLeftSourceTableOnly() // 测试对左外连接虚拟表执行带PutIfExists条件的Put操作时应只将条件应用到左源表
          throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段注释
    VirtualTableInfo virtualTableInfo = createVirtualTableInfo(VirtualTableJoinType.LEFT_OUTER); // 创建左外连接虚拟表信息
    when(virtualTableInfoManager.getVirtualTableInfo(NAMESPACE, TABLE)) // 模拟获取虚拟表信息
        .thenReturn(virtualTableInfo); // 返回虚拟表信息
    when(tableMetadataManager.getTableMetadata("left_ns", "left_table")) // 模拟获取左表元数据
        .thenReturn(createLeftSourceTableMetadata()); // 返回左源表元数据
    when(tableMetadataManager.getTableMetadata("right_ns", "right_table")) // 模拟获取右表元数据
        .thenReturn(createRightSourceTableMetadata()); // 返回右源表元数据
    when(jdbcService.mutate(any(), any())).thenReturn(true); // 模拟JdbcService的mutate方法返回true

    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .textValue("left_col1", "left_val1") // 设置左表列值
            .textValue("right_col1", "right_val1") // 设置右表列值
            .condition(ConditionBuilder.putIfExists()) // 设置条件为存在时更新
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建Put对象

    // Act // 执行阶段注释
    jdbcDatabase.put(put); // 执行Put操作

    // Assert // 验证阶段注释
    Put expectedLeftPut = // 创建期望的左表Put对象
        Put.newBuilder() // 使用构建器模式
            .namespace("left_ns") // 设置左表命名空间
            .table("left_table") // 设置左表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .textValue("left_col1", "left_val1") // 设置左表列值
            .condition(ConditionBuilder.putIfExists()) // 设置条件为存在时更新
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建期望的左表Put对象

    Put expectedRightPut = // 创建期望的右表Put对象
        Put.newBuilder() // 使用构建器模式
            .namespace("right_ns") // 设置右表命名空间
            .table("right_table") // 设置右表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .textValue("right_col1", "right_val1") // 设置右表列值
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建期望的右表Put对象（无条件）

    @SuppressWarnings("unchecked") // 抑制类型转换警告
    ArgumentCaptor<List<Mutation>> mutationsCaptor = ArgumentCaptor.forClass(List.class); // 创建参数捕获器
    verify(jdbcService).mutate(mutationsCaptor.capture(), any()); // 验证JdbcService的mutate方法被调用并捕获参数

    List<Mutation> mutations = mutationsCaptor.getValue(); // 获取捕获的参数值
    assertThat(mutations).hasSize(2); // 验证变更操作列表大小为2
    assertThat(mutations.get(0)).isEqualTo(expectedLeftPut); // 验证第一个变更操作等于期望的左表Put
    assertThat(mutations.get(1)).isEqualTo(expectedRightPut); // 验证第二个变更操作等于期望的右表Put

    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void put_ForVirtualTableWithPutIf_ShouldDivideConditionsBasedOnColumns() throws Exception { // 测试对虚拟表执行带PutIf条件的Put操作时应根据列拆分条件
    // Arrange // 准备阶段注释
    VirtualTableInfo virtualTableInfo = createVirtualTableInfo(VirtualTableJoinType.INNER); // 创建内连接虚拟表信息
    when(virtualTableInfoManager.getVirtualTableInfo(NAMESPACE, TABLE)) // 模拟获取虚拟表信息
        .thenReturn(virtualTableInfo); // 返回虚拟表信息
    when(tableMetadataManager.getTableMetadata("left_ns", "left_table")) // 模拟获取左表元数据
        .thenReturn(createLeftSourceTableMetadata()); // 返回左源表元数据
    when(tableMetadataManager.getTableMetadata("right_ns", "right_table")) // 模拟获取右表元数据
        .thenReturn(createRightSourceTableMetadata()); // 返回右源表元数据
    when(jdbcService.mutate(any(), any())).thenReturn(true); // 模拟JdbcService的mutate方法返回true

    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .textValue("left_col1", "left_val1") // 设置左表列值
            .textValue("right_col1", "right_val1") // 设置右表列值
            .condition( // 设置条件
                ConditionBuilder.putIf( // 使用putIf条件构建器
                        ConditionBuilder.column("left_col1").isEqualToText("check_val")) // 左表列等于指定值
                    .and(ConditionBuilder.column("right_col1").isEqualToText("check_val2")) // 右表列等于指定值
                    .build()) // 构建条件
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建Put对象

    // Act // 执行阶段注释
    jdbcDatabase.put(put); // 执行Put操作

    // Assert // 验证阶段注释
    Put expectedLeftPut = // 创建期望的左表Put对象
        Put.newBuilder() // 使用构建器模式
            .namespace("left_ns") // 设置左表命名空间
            .table("left_table") // 设置左表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .textValue("left_col1", "left_val1") // 设置左表列值
            .condition( // 设置条件
                ConditionBuilder.putIf( // 使用putIf条件构建器
                        ConditionBuilder.column("left_col1").isEqualToText("check_val")) // 左表列等于指定值
                    .build()) // 构建条件
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建期望的左表Put对象

    Put expectedRightPut = // 创建期望的右表Put对象
        Put.newBuilder() // 使用构建器模式
            .namespace("right_ns") // 设置右表命名空间
            .table("right_table") // 设置右表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .textValue("right_col1", "right_val1") // 设置右表列值
            .condition( // 设置条件
                ConditionBuilder.putIf( // 使用putIf条件构建器
                        ConditionBuilder.column("right_col1").isEqualToText("check_val2")) // 右表列等于指定值
                    .build()) // 构建条件
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建期望的右表Put对象

    @SuppressWarnings("unchecked") // 抑制类型转换警告
    ArgumentCaptor<List<Mutation>> mutationsCaptor = ArgumentCaptor.forClass(List.class); // 创建参数捕获器
    verify(jdbcService).mutate(mutationsCaptor.capture(), any()); // 验证JdbcService的mutate方法被调用并捕获参数

    List<Mutation> mutations = mutationsCaptor.getValue(); // 获取捕获的参数值
    assertThat(mutations).hasSize(2); // 验证变更操作列表大小为2
    assertThat(mutations.get(0)).isEqualTo(expectedLeftPut); // 验证第一个变更操作等于期望的左表Put
    assertThat(mutations.get(1)).isEqualTo(expectedRightPut); // 验证第二个变更操作等于期望的右表Put

    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void // 测试方法名称
      put_ForVirtualTableWithLeftOuterJoinAndAllIsNullConditionsOnRightTable_ShouldUsePutIfNotExists() // 测试对左外连接虚拟表执行Put操作且右表所有条件都为IsNull时应使用PutIfNotExists
          throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段注释
    VirtualTableInfo virtualTableInfo = createVirtualTableInfo(VirtualTableJoinType.LEFT_OUTER); // 创建左外连接虚拟表信息
    when(virtualTableInfoManager.getVirtualTableInfo(NAMESPACE, TABLE)) // 模拟获取虚拟表信息
        .thenReturn(virtualTableInfo); // 返回虚拟表信息
    when(tableMetadataManager.getTableMetadata("left_ns", "left_table")) // 模拟获取左表元数据
        .thenReturn(createLeftSourceTableMetadata()); // 返回左源表元数据
    when(tableMetadataManager.getTableMetadata("right_ns", "right_table")) // 模拟获取右表元数据
        .thenReturn(createRightSourceTableMetadata()); // 返回右源表元数据
    when(jdbcService.mutate(any(), any())).thenReturn(true); // 模拟JdbcService的mutate方法返回true

    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .textValue("left_col1", "left_val1") // 设置左表列值
            .textValue("right_col1", "right_val1") // 设置右表列值
            .condition( // 设置条件
                ConditionBuilder.putIf( // 使用putIf条件构建器
                        ConditionBuilder.column("left_col1").isEqualToText("check_val")) // 左表列等于指定值
                    .and(ConditionBuilder.column("right_col1").isNullText()) // 右表列为空
                    .and(ConditionBuilder.column("right_col2").isNullInt()) // 右表列为空
                    .build()) // 构建条件
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建Put对象

    // Act // 执行阶段注释
    jdbcDatabase.put(put); // 执行Put操作

    // Assert // 验证阶段注释
    Put expectedLeftPut = // 创建期望的左表Put对象
        Put.newBuilder() // 使用构建器模式
            .namespace("left_ns") // 设置左表命名空间
            .table("left_table") // 设置左表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .textValue("left_col1", "left_val1") // 设置左表列值
            .condition( // 设置条件
                ConditionBuilder.putIf( // 使用putIf条件构建器
                        ConditionBuilder.column("left_col1").isEqualToText("check_val")) // 左表列等于指定值
                    .build()) // 构建条件
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建期望的左表Put对象

    Put expectedRightPut = // 创建期望的右表Put对象
        Put.newBuilder() // 使用构建器模式
            .namespace("right_ns") // 设置右表命名空间
            .table("right_table") // 设置右表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .textValue("right_col1", "right_val1") // 设置右表列值
            .condition(ConditionBuilder.putIfNotExists()) // 设置条件为不存在时插入
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建期望的右表Put对象

    @SuppressWarnings("unchecked") // 抑制类型转换警告
    ArgumentCaptor<List<Mutation>> mutationsCaptor = ArgumentCaptor.forClass(List.class); // 创建参数捕获器
    verify(jdbcService).mutate(mutationsCaptor.capture(), any()); // 验证JdbcService的mutate方法被调用并捕获参数

    List<Mutation> mutations = mutationsCaptor.getValue(); // 获取捕获的参数值
    assertThat(mutations).hasSize(2); // 验证变更操作列表大小为2
    assertThat(mutations.get(0)).isEqualTo(expectedLeftPut); // 验证第一个变更操作等于期望的左表Put
    assertThat(mutations.get(1)).isEqualTo(expectedRightPut); // 验证第二个变更操作等于期望的右表Put

    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void // 测试方法名称
      put_ForVirtualTableWithLeftOuterJoinAndMixedConditionsOnRightTable_ShouldUsePutIfWithAllConditions() // 测试对左外连接虚拟表执行Put操作且右表有混合条件时应使用PutIf并包含所有条件
          throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段注释
    VirtualTableInfo virtualTableInfo = createVirtualTableInfo(VirtualTableJoinType.LEFT_OUTER); // 创建左外连接虚拟表信息
    when(virtualTableInfoManager.getVirtualTableInfo(NAMESPACE, TABLE)) // 模拟获取虚拟表信息
        .thenReturn(virtualTableInfo); // 返回虚拟表信息
    when(tableMetadataManager.getTableMetadata("left_ns", "left_table")) // 模拟获取左表元数据
        .thenReturn(createLeftSourceTableMetadata()); // 返回左源表元数据
    when(tableMetadataManager.getTableMetadata("right_ns", "right_table")) // 模拟获取右表元数据
        .thenReturn(createRightSourceTableMetadata()); // 返回右源表元数据
    when(jdbcService.mutate(any(), any())).thenReturn(true); // 模拟JdbcService的mutate方法返回true

    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .textValue("left_col1", "left_val1") // 设置左表列值
            .textValue("right_col1", "right_val1") // 设置右表列值
            .condition( // 设置条件
                ConditionBuilder.putIf( // 使用putIf条件构建器
                        ConditionBuilder.column("left_col1").isEqualToText("check_val")) // 左表列等于指定值
                    .and(ConditionBuilder.column("right_col1").isNullText()) // 右表列为空
                    .and(ConditionBuilder.column("right_col2").isEqualToInt(123)) // 右表列等于指定值
                    .build()) // 构建条件
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建Put对象

    // Act // 执行阶段注释
    jdbcDatabase.put(put); // 执行Put操作

    // Assert // 验证阶段注释
    Put expectedLeftPut = // 创建期望的左表Put对象
        Put.newBuilder() // 使用构建器模式
            .namespace("left_ns") // 设置左表命名空间
            .table("left_table") // 设置左表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .textValue("left_col1", "left_val1") // 设置左表列值
            .condition( // 设置条件
                ConditionBuilder.putIf( // 使用putIf条件构建器
                        ConditionBuilder.column("left_col1").isEqualToText("check_val")) // 左表列等于指定值
                    .build()) // 构建条件
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建期望的左表Put对象

    Put expectedRightPut = // 创建期望的右表Put对象
        Put.newBuilder() // 使用构建器模式
            .namespace("right_ns") // 设置右表命名空间
            .table("right_table") // 设置右表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .textValue("right_col1", "right_val1") // 设置右表列值
            .condition( // 设置条件
                ConditionBuilder.putIf(ConditionBuilder.column("right_col1").isNullText()) // 右表列为空
                    .and(ConditionBuilder.column("right_col2").isEqualToInt(123)) // 右表列等于指定值
                    .build()) // 构建条件
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建期望的右表Put对象

    @SuppressWarnings("unchecked") // 抑制类型转换警告
    ArgumentCaptor<List<Mutation>> mutationsCaptor = ArgumentCaptor.forClass(List.class); // 创建参数捕获器
    verify(jdbcService).mutate(mutationsCaptor.capture(), any()); // 验证JdbcService的mutate方法被调用并捕获参数

    List<Mutation> mutations = mutationsCaptor.getValue(); // 获取捕获的参数值
    assertThat(mutations).hasSize(2); // 验证变更操作列表大小为2
    assertThat(mutations.get(0)).isEqualTo(expectedLeftPut); // 验证第一个变更操作等于期望的左表Put
    assertThat(mutations.get(1)).isEqualTo(expectedRightPut); // 验证第二个变更操作等于期望的右表Put

    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void // 测试方法名称
      put_ForVirtualTableWithLeftOuterJoinAndAllIsNullConditionsOnRightTableWithDisabledConversion_ShouldUsePutIfWithAllConditions() // 测试对左外连接虚拟表执行Put操作且禁用转换时应使用PutIf并包含所有条件
          throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段注释
    VirtualTableInfo virtualTableInfo = createVirtualTableInfo(VirtualTableJoinType.LEFT_OUTER); // 创建左外连接虚拟表信息
    when(virtualTableInfoManager.getVirtualTableInfo(NAMESPACE, TABLE)) // 模拟获取虚拟表信息
        .thenReturn(virtualTableInfo); // 返回虚拟表信息
    when(tableMetadataManager.getTableMetadata("left_ns", "left_table")) // 模拟获取左表元数据
        .thenReturn(createLeftSourceTableMetadata()); // 返回左源表元数据
    when(tableMetadataManager.getTableMetadata("right_ns", "right_table")) // 模拟获取右表元数据
        .thenReturn(createRightSourceTableMetadata()); // 返回右源表元数据
    when(jdbcService.mutate(any(), any())).thenReturn(true); // 模拟JdbcService的mutate方法返回true

    Map<String, String> attributes = new HashMap<>(); // 创建属性映射
    JdbcOperationAttributes.setLeftOuterVirtualTablePutIfIsNullOnRightColumnsConversionEnabled( // 设置属性
        attributes, false); // 禁用左外连接虚拟表右表IsNull条件转换

    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .textValue("left_col1", "left_val1") // 设置左表列值
            .textValue("right_col1", "right_val1") // 设置右表列值
            .condition( // 设置条件
                ConditionBuilder.putIf( // 使用putIf条件构建器
                        ConditionBuilder.column("left_col1").isEqualToText("check_val")) // 左表列等于指定值
                    .and(ConditionBuilder.column("right_col1").isNullText()) // 右表列为空
                    .and(ConditionBuilder.column("right_col2").isNullInt()) // 右表列为空
                    .build()) // 构建条件
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .attributes(attributes) // 设置属性
            .build(); // 构建Put对象

    // Act // 执行阶段注释
    jdbcDatabase.put(put); // 执行Put操作

    // Assert // 验证阶段注释
    Put expectedLeftPut = // 创建期望的左表Put对象
        Put.newBuilder() // 使用构建器模式
            .namespace("left_ns") // 设置左表命名空间
            .table("left_table") // 设置左表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .textValue("left_col1", "left_val1") // 设置左表列值
            .condition( // 设置条件
                ConditionBuilder.putIf( // 使用putIf条件构建器
                        ConditionBuilder.column("left_col1").isEqualToText("check_val")) // 左表列等于指定值
                    .build()) // 构建条件
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .attributes(attributes) // 设置属性
            .build(); // 构建期望的左表Put对象

    Put expectedRightPut = // 创建期望的右表Put对象
        Put.newBuilder() // 使用构建器模式
            .namespace("right_ns") // 设置右表命名空间
            .table("right_table") // 设置右表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .textValue("right_col1", "right_val1") // 设置右表列值
            .condition( // 设置条件
                ConditionBuilder.putIf(ConditionBuilder.column("right_col1").isNullText()) // 右表列为空
                    .and(ConditionBuilder.column("right_col2").isNullInt()) // 右表列为空
                    .build()) // 构建条件
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .attributes(attributes) // 设置属性
            .build(); // 构建期望的右表Put对象

    @SuppressWarnings("unchecked") // 抑制类型转换警告
    ArgumentCaptor<List<Mutation>> mutationsCaptor = ArgumentCaptor.forClass(List.class); // 创建参数捕获器
    verify(jdbcService).mutate(mutationsCaptor.capture(), any()); // 验证JdbcService的mutate方法被调用并捕获参数

    List<Mutation> mutations = mutationsCaptor.getValue(); // 获取捕获的参数值
    assertThat(mutations).hasSize(2); // 验证变更操作列表大小为2
    assertThat(mutations.get(0)).isEqualTo(expectedLeftPut); // 验证第一个变更操作等于期望的左表Put
    assertThat(mutations.get(1)).isEqualTo(expectedRightPut); // 验证第二个变更操作等于期望的右表Put

    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void // 测试方法名称
      delete_ForVirtualTableWithDeleteIfExistsAndInnerJoin_ShouldApplyConditionToBothSourceTables() // 测试对内连接虚拟表执行带DeleteIfExists条件的Delete操作时应将条件应用到两个源表
          throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段注释
    VirtualTableInfo virtualTableInfo = createVirtualTableInfo(VirtualTableJoinType.INNER); // 创建内连接虚拟表信息
    when(virtualTableInfoManager.getVirtualTableInfo(NAMESPACE, TABLE)) // 模拟获取虚拟表信息
        .thenReturn(virtualTableInfo); // 返回虚拟表信息
    when(tableMetadataManager.getTableMetadata("left_ns", "left_table")) // 模拟获取左表元数据
        .thenReturn(createLeftSourceTableMetadata()); // 返回左源表元数据
    when(tableMetadataManager.getTableMetadata("right_ns", "right_table")) // 模拟获取右表元数据
        .thenReturn(createRightSourceTableMetadata()); // 返回右源表元数据
    when(jdbcService.mutate(any(), any())).thenReturn(true); // 模拟JdbcService的mutate方法返回true

    Delete delete = // 创建Delete操作对象
        Delete.newBuilder() // 使用构建器模式
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .condition(ConditionBuilder.deleteIfExists()) // 设置条件为存在时删除
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建Delete对象

    // Act // 执行阶段注释
    jdbcDatabase.delete(delete); // 执行Delete操作

    // Assert // 验证阶段注释
    Delete expectedLeftDelete = // 创建期望的左表Delete对象
        Delete.newBuilder() // 使用构建器模式
            .namespace("left_ns") // 设置左表命名空间
            .table("left_table") // 设置左表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .condition(ConditionBuilder.deleteIfExists()) // 设置条件为存在时删除
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建期望的左表Delete对象

    Delete expectedRightDelete = // 创建期望的右表Delete对象
        Delete.newBuilder() // 使用构建器模式
            .namespace("right_ns") // 设置右表命名空间
            .table("right_table") // 设置右表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .condition(ConditionBuilder.deleteIfExists()) // 设置条件为存在时删除
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建期望的右表Delete对象

    @SuppressWarnings("unchecked") // 抑制类型转换警告
    ArgumentCaptor<List<Mutation>> mutationsCaptor = ArgumentCaptor.forClass(List.class); // 创建参数捕获器
    verify(jdbcService).mutate(mutationsCaptor.capture(), any()); // 验证JdbcService的mutate方法被调用并捕获参数

    List<Mutation> mutations = mutationsCaptor.getValue(); // 获取捕获的参数值
    assertThat(mutations).hasSize(2); // 验证变更操作列表大小为2
    assertThat(mutations.get(0)).isEqualTo(expectedLeftDelete); // 验证第一个变更操作等于期望的左表Delete
    assertThat(mutations.get(1)).isEqualTo(expectedRightDelete); // 验证第二个变更操作等于期望的右表Delete

    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void // 测试方法名称
      delete_ForVirtualTableWithDeleteIfExistsAndLeftOuterJoin_ShouldApplyConditionToLeftSourceTableOnly() // 测试对左外连接虚拟表执行带DeleteIfExists条件的Delete操作时应只将条件应用到左源表
          throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段注释
    VirtualTableInfo virtualTableInfo = createVirtualTableInfo(VirtualTableJoinType.LEFT_OUTER); // 创建左外连接虚拟表信息
    when(virtualTableInfoManager.getVirtualTableInfo(NAMESPACE, TABLE)) // 模拟获取虚拟表信息
        .thenReturn(virtualTableInfo); // 返回虚拟表信息
    when(tableMetadataManager.getTableMetadata("left_ns", "left_table")) // 模拟获取左表元数据
        .thenReturn(createLeftSourceTableMetadata()); // 返回左源表元数据
    when(tableMetadataManager.getTableMetadata("right_ns", "right_table")) // 模拟获取右表元数据
        .thenReturn(createRightSourceTableMetadata()); // 返回右源表元数据
    when(jdbcService.mutate(any(), any())).thenReturn(true); // 模拟JdbcService的mutate方法返回true

    Delete delete = // 创建Delete操作对象
        Delete.newBuilder() // 使用构建器模式
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .condition(ConditionBuilder.deleteIfExists()) // 设置条件为存在时删除
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建Delete对象

    // Act // 执行阶段注释
    jdbcDatabase.delete(delete); // 执行Delete操作

    // Assert // 验证阶段注释
    Delete expectedLeftDelete = // 创建期望的左表Delete对象
        Delete.newBuilder() // 使用构建器模式
            .namespace("left_ns") // 设置左表命名空间
            .table("left_table") // 设置左表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .condition(ConditionBuilder.deleteIfExists()) // 设置条件为存在时删除
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建期望的左表Delete对象

    Delete expectedRightDelete = // 创建期望的右表Delete对象
        Delete.newBuilder() // 使用构建器模式
            .namespace("right_ns") // 设置右表命名空间
            .table("right_table") // 设置右表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建期望的右表Delete对象（无条件）

    @SuppressWarnings("unchecked") // 抑制类型转换警告
    ArgumentCaptor<List<Mutation>> mutationsCaptor = ArgumentCaptor.forClass(List.class); // 创建参数捕获器
    verify(jdbcService).mutate(mutationsCaptor.capture(), any()); // 验证JdbcService的mutate方法被调用并捕获参数

    List<Mutation> mutations = mutationsCaptor.getValue(); // 获取捕获的参数值
    assertThat(mutations).hasSize(2); // 验证变更操作列表大小为2
    assertThat(mutations.get(0)).isEqualTo(expectedLeftDelete); // 验证第一个变更操作等于期望的左表Delete
    assertThat(mutations.get(1)).isEqualTo(expectedRightDelete); // 验证第二个变更操作等于期望的右表Delete

    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void delete_ForVirtualTableWithDeleteIf_ShouldDivideConditionsBasedOnColumns() // 测试对虚拟表执行带DeleteIf条件的Delete操作时应根据列拆分条件
      throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段注释
    VirtualTableInfo virtualTableInfo = createVirtualTableInfo(VirtualTableJoinType.INNER); // 创建内连接虚拟表信息
    when(virtualTableInfoManager.getVirtualTableInfo(NAMESPACE, TABLE)) // 模拟获取虚拟表信息
        .thenReturn(virtualTableInfo); // 返回虚拟表信息
    when(tableMetadataManager.getTableMetadata("left_ns", "left_table")) // 模拟获取左表元数据
        .thenReturn(createLeftSourceTableMetadata()); // 返回左源表元数据
    when(tableMetadataManager.getTableMetadata("right_ns", "right_table")) // 模拟获取右表元数据
        .thenReturn(createRightSourceTableMetadata()); // 返回右源表元数据
    when(jdbcService.mutate(any(), any())).thenReturn(true); // 模拟JdbcService的mutate方法返回true

    Delete delete = // 创建Delete操作对象
        Delete.newBuilder() // 使用构建器模式
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .condition( // 设置条件
                ConditionBuilder.deleteIf( // 使用deleteIf条件构建器
                        ConditionBuilder.column("left_col1").isEqualToText("check_val")) // 左表列等于指定值
                    .and(ConditionBuilder.column("right_col1").isEqualToText("check_val2")) // 右表列等于指定值
                    .build()) // 构建条件
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建Delete对象

    // Act // 执行阶段注释
    jdbcDatabase.delete(delete); // 执行Delete操作

    // Assert // 验证阶段注释
    Delete expectedLeftDelete = // 创建期望的左表Delete对象
        Delete.newBuilder() // 使用构建器模式
            .namespace("left_ns") // 设置左表命名空间
            .table("left_table") // 设置左表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .condition( // 设置条件
                ConditionBuilder.deleteIf( // 使用deleteIf条件构建器
                        ConditionBuilder.column("left_col1").isEqualToText("check_val")) // 左表列等于指定值
                    .build()) // 构建条件
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建期望的左表Delete对象

    Delete expectedRightDelete = // 创建期望的右表Delete对象
        Delete.newBuilder() // 使用构建器模式
            .namespace("right_ns") // 设置右表命名空间
            .table("right_table") // 设置右表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .condition( // 设置条件
                ConditionBuilder.deleteIf( // 使用deleteIf条件构建器
                        ConditionBuilder.column("right_col1").isEqualToText("check_val2")) // 右表列等于指定值
                    .build()) // 构建条件
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建期望的右表Delete对象

    @SuppressWarnings("unchecked") // 抑制类型转换警告
    ArgumentCaptor<List<Mutation>> mutationsCaptor = ArgumentCaptor.forClass(List.class); // 创建参数捕获器
    verify(jdbcService).mutate(mutationsCaptor.capture(), any()); // 验证JdbcService的mutate方法被调用并捕获参数

    List<Mutation> mutations = mutationsCaptor.getValue(); // 获取捕获的参数值
    assertThat(mutations).hasSize(2); // 验证变更操作列表大小为2
    assertThat(mutations.get(0)).isEqualTo(expectedLeftDelete); // 验证第一个变更操作等于期望的左表Delete
    assertThat(mutations.get(1)).isEqualTo(expectedRightDelete); // 验证第二个变更操作等于期望的右表Delete

    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void // 测试方法名称
      delete_ForVirtualTableWithLeftOuterJoinAndAllIsNullConditionsOnRightTable_ShouldThrowException() // 测试对左外连接虚拟表执行Delete操作且右表所有条件都为IsNull时应抛出异常
          throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段注释
    VirtualTableInfo virtualTableInfo = createVirtualTableInfo(VirtualTableJoinType.LEFT_OUTER); // 创建左外连接虚拟表信息
    when(virtualTableInfoManager.getVirtualTableInfo(NAMESPACE, TABLE)) // 模拟获取虚拟表信息
        .thenReturn(virtualTableInfo); // 返回虚拟表信息
    when(tableMetadataManager.getTableMetadata("left_ns", "left_table")) // 模拟获取左表元数据
        .thenReturn(createLeftSourceTableMetadata()); // 返回左源表元数据
    when(tableMetadataManager.getTableMetadata("right_ns", "right_table")) // 模拟获取右表元数据
        .thenReturn(createRightSourceTableMetadata()); // 返回右源表元数据

    Delete delete = // 创建Delete操作对象
        Delete.newBuilder() // 使用构建器模式
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .condition( // 设置条件
                ConditionBuilder.deleteIf( // 使用deleteIf条件构建器
                        ConditionBuilder.column("left_col1").isEqualToText("check_val")) // 左表列等于指定值
                    .and(ConditionBuilder.column("right_col1").isNullText()) // 右表列为空
                    .and(ConditionBuilder.column("right_col2").isNullInt()) // 右表列为空
                    .build()) // 构建条件
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建Delete对象

    // Act & Assert // 执行并验证阶段注释
    assertThatThrownBy(() -> jdbcDatabase.delete(delete)) // 验证执行删除操作时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的是IllegalArgumentException
  }

  @Test // 标记为测试方法
  public void // 测试方法名称
      delete_ForVirtualTableWithLeftOuterJoinAndMixedConditionsOnRightTable_ShouldUseDeleteIfWithAllConditions() // 测试对左外连接虚拟表执行Delete操作且右表有混合条件时应使用DeleteIf并包含所有条件
          throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段注释
    VirtualTableInfo virtualTableInfo = createVirtualTableInfo(VirtualTableJoinType.LEFT_OUTER); // 创建左外连接虚拟表信息
    when(virtualTableInfoManager.getVirtualTableInfo(NAMESPACE, TABLE)) // 模拟获取虚拟表信息
        .thenReturn(virtualTableInfo); // 返回虚拟表信息
    when(tableMetadataManager.getTableMetadata("left_ns", "left_table")) // 模拟获取左表元数据
        .thenReturn(createLeftSourceTableMetadata()); // 返回左源表元数据
    when(tableMetadataManager.getTableMetadata("right_ns", "right_table")) // 模拟获取右表元数据
        .thenReturn(createRightSourceTableMetadata()); // 返回右源表元数据
    when(jdbcService.mutate(any(), any())).thenReturn(true); // 模拟JdbcService的mutate方法返回true

    Delete delete = // 创建Delete操作对象
        Delete.newBuilder() // 使用构建器模式
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .condition( // 设置条件
                ConditionBuilder.deleteIf( // 使用deleteIf条件构建器
                        ConditionBuilder.column("left_col1").isEqualToText("check_val")) // 左表列等于指定值
                    .and(ConditionBuilder.column("right_col1").isNullText()) // 右表列为空
                    .and(ConditionBuilder.column("right_col2").isEqualToInt(123)) // 右表列等于指定值
                    .build()) // 构建条件
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建Delete对象

    // Act // 执行阶段注释
    jdbcDatabase.delete(delete); // 执行Delete操作

    // Assert // 验证阶段注释
    Delete expectedLeftDelete = // 创建期望的左表Delete对象
        Delete.newBuilder() // 使用构建器模式
            .namespace("left_ns") // 设置左表命名空间
            .table("left_table") // 设置左表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .condition( // 设置条件
                ConditionBuilder.deleteIf( // 使用deleteIf条件构建器
                        ConditionBuilder.column("left_col1").isEqualToText("check_val")) // 左表列等于指定值
                    .build()) // 构建条件
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建期望的左表Delete对象

    Delete expectedRightDelete = // 创建期望的右表Delete对象
        Delete.newBuilder() // 使用构建器模式
            .namespace("right_ns") // 设置右表命名空间
            .table("right_table") // 设置右表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .condition( // 设置条件
                ConditionBuilder.deleteIf(ConditionBuilder.column("right_col1").isNullText()) // 右表列为空
                    .and(ConditionBuilder.column("right_col2").isEqualToInt(123)) // 右表列等于指定值
                    .build()) // 构建条件
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建期望的右表Delete对象

    @SuppressWarnings("unchecked") // 抑制类型转换警告
    ArgumentCaptor<List<Mutation>> mutationsCaptor = ArgumentCaptor.forClass(List.class); // 创建参数捕获器
    verify(jdbcService).mutate(mutationsCaptor.capture(), any()); // 验证JdbcService的mutate方法被调用并捕获参数

    List<Mutation> mutations = mutationsCaptor.getValue(); // 获取捕获的参数值
    assertThat(mutations).hasSize(2); // 验证变更操作列表大小为2
    assertThat(mutations.get(0)).isEqualTo(expectedLeftDelete); // 验证第一个变更操作等于期望的左表Delete
    assertThat(mutations.get(1)).isEqualTo(expectedRightDelete); // 验证第二个变更操作等于期望的右表Delete

    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void // 测试方法名称
      delete_ForVirtualTableWithLeftOuterJoinAndAllIsNullConditionsOnRightTableWithAllowedAttribute_ShouldDeleteProperly() // 测试对左外连接虚拟表执行Delete操作且允许右表IsNull条件时应正确删除
          throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段注释
    VirtualTableInfo virtualTableInfo = createVirtualTableInfo(VirtualTableJoinType.LEFT_OUTER); // 创建左外连接虚拟表信息
    when(virtualTableInfoManager.getVirtualTableInfo(NAMESPACE, TABLE)) // 模拟获取虚拟表信息
        .thenReturn(virtualTableInfo); // 返回虚拟表信息
    when(tableMetadataManager.getTableMetadata("left_ns", "left_table")) // 模拟获取左表元数据
        .thenReturn(createLeftSourceTableMetadata()); // 返回左源表元数据
    when(tableMetadataManager.getTableMetadata("right_ns", "right_table")) // 模拟获取右表元数据
        .thenReturn(createRightSourceTableMetadata()); // 返回右源表元数据
    when(jdbcService.mutate(any(), any())).thenReturn(true); // 模拟JdbcService的mutate方法返回true

    Map<String, String> attributes = new HashMap<>(); // 创建属性映射
    JdbcOperationAttributes.setLeftOuterVirtualTableDeleteIfIsNullOnRightColumnsAllowed( // 设置属性
        attributes, true); // 允许左外连接虚拟表DeleteIf右表IsNull条件

    Delete delete = // 创建Delete操作对象
        Delete.newBuilder() // 使用构建器模式
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .condition( // 设置条件
                ConditionBuilder.deleteIf( // 使用deleteIf条件构建器
                        ConditionBuilder.column("left_col1").isEqualToText("check_val")) // 左表列等于指定值
                    .and(ConditionBuilder.column("right_col1").isNullText()) // 右表列为空
                    .and(ConditionBuilder.column("right_col2").isNullInt()) // 右表列为空
                    .build()) // 构建条件
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .attributes(attributes) // 设置属性
            .build(); // 构建Delete对象

    // Act // 执行阶段注释
    jdbcDatabase.delete(delete); // 执行Delete操作

    // Assert // 验证阶段注释
    Delete expectedLeftDelete = // 创建期望的左表Delete对象
        Delete.newBuilder() // 使用构建器模式
            .namespace("left_ns") // 设置左表命名空间
            .table("left_table") // 设置左表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .condition( // 设置条件
                ConditionBuilder.deleteIf( // 使用deleteIf条件构建器
                        ConditionBuilder.column("left_col1").isEqualToText("check_val")) // 左表列等于指定值
                    .build()) // 构建条件
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .attributes(attributes) // 设置属性
            .build(); // 构建期望的左表Delete对象

    Delete expectedRightDelete = // 创建期望的右表Delete对象
        Delete.newBuilder() // 使用构建器模式
            .namespace("right_ns") // 设置右表命名空间
            .table("right_table") // 设置右表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .condition( // 设置条件
                ConditionBuilder.deleteIf(ConditionBuilder.column("right_col1").isNullText()) // 右表列为空
                    .and(ConditionBuilder.column("right_col2").isNullInt()) // 右表列为空
                    .build()) // 构建条件
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .attributes(attributes) // 设置属性
            .build(); // 构建期望的右表Delete对象

    @SuppressWarnings("unchecked") // 抑制类型转换警告
    ArgumentCaptor<List<Mutation>> mutationsCaptor = ArgumentCaptor.forClass(List.class); // 创建参数捕获器
    verify(jdbcService).mutate(mutationsCaptor.capture(), any()); // 验证JdbcService的mutate方法被调用并捕获参数

    List<Mutation> mutations = mutationsCaptor.getValue(); // 获取捕获的参数值
    // For LEFT_OUTER join with IS_NULL conditions allowed, both deletes should be created // 对于允许IsNull条件的左外连接，应该创建两个删除操作
    assertThat(mutations).hasSize(2); // 验证变更操作列表大小为2
    assertThat(mutations.get(0)).isEqualTo(expectedLeftDelete); // 验证第一个变更操作等于期望的左表Delete
    assertThat(mutations.get(1)).isEqualTo(expectedRightDelete); // 验证第二个变更操作等于期望的右表Delete

    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void mutate_ForVirtualTableWithPutAndDelete_ShouldDivideIntoSourceTables() // 测试对虚拟表执行包含Put和Delete的Mutate操作时应拆分为源表
      throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段注释
    VirtualTableInfo virtualTableInfo = createVirtualTableInfo(VirtualTableJoinType.INNER); // 创建内连接虚拟表信息
    when(virtualTableInfoManager.getVirtualTableInfo(NAMESPACE, TABLE)) // 模拟获取虚拟表信息
        .thenReturn(virtualTableInfo); // 返回虚拟表信息
    when(tableMetadataManager.getTableMetadata("left_ns", "left_table")) // 模拟获取左表元数据
        .thenReturn(createLeftSourceTableMetadata()); // 返回左源表元数据
    when(tableMetadataManager.getTableMetadata("right_ns", "right_table")) // 模拟获取右表元数据
        .thenReturn(createRightSourceTableMetadata()); // 返回右源表元数据
    when(jdbcService.mutate(any(), any())).thenReturn(true); // 模拟JdbcService的mutate方法返回true

    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .textValue("left_col1", "left_val1") // 设置左表列值
            .textValue("right_col1", "right_val1") // 设置右表列值
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建Put对象

    Delete delete = // 创建Delete操作对象
        Delete.newBuilder() // 使用构建器模式
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("pk1", "val2")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val2")) // 设置聚类键
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建Delete对象

    // Act // 执行阶段注释
    jdbcDatabase.mutate(Arrays.asList(put, delete)); // 执行Mutate操作

    // Assert // 验证阶段注释
    Put expectedLeftPut = // 创建期望的左表Put对象
        Put.newBuilder() // 使用构建器模式
            .namespace("left_ns") // 设置左表命名空间
            .table("left_table") // 设置左表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .textValue("left_col1", "left_val1") // 设置左表列值
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建期望的左表Put对象

    Put expectedRightPut = // 创建期望的右表Put对象
        Put.newBuilder() // 使用构建器模式
            .namespace("right_ns") // 设置右表命名空间
            .table("right_table") // 设置右表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .textValue("right_col1", "right_val1") // 设置右表列值
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建期望的右表Put对象

    Delete expectedLeftDelete = // 创建期望的左表Delete对象
        Delete.newBuilder() // 使用构建器模式
            .namespace("left_ns") // 设置左表命名空间
            .table("left_table") // 设置左表表名
            .partitionKey(Key.ofText("pk1", "val2")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val2")) // 设置聚类键
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建期望的左表Delete对象

    Delete expectedRightDelete = // 创建期望的右表Delete对象
        Delete.newBuilder() // 使用构建器模式
            .namespace("right_ns") // 设置右表命名空间
            .table("right_table") // 设置右表表名
            .partitionKey(Key.ofText("pk1", "val2")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val2")) // 设置聚类键
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建期望的右表Delete对象

    @SuppressWarnings("unchecked") // 抑制类型转换警告
    ArgumentCaptor<List<Mutation>> mutationsCaptor = ArgumentCaptor.forClass(List.class); // 创建参数捕获器
    verify(jdbcService).mutate(mutationsCaptor.capture(), any()); // 验证JdbcService的mutate方法被调用并捕获参数

    List<Mutation> mutations = mutationsCaptor.getValue(); // 获取捕获的参数值
    // 2 Puts (from Put divided) + 2 Deletes (from Delete divided) = 4 mutations // 2个Put（来自Put拆分）+ 2个Delete（来自Delete拆分）= 4个变更操作
    assertThat(mutations).hasSize(4); // 验证变更操作列表大小为4
    assertThat(mutations.get(0)).isEqualTo(expectedLeftPut); // 验证第一个变更操作等于期望的左表Put
    assertThat(mutations.get(1)).isEqualTo(expectedRightPut); // 验证第二个变更操作等于期望的右表Put
    assertThat(mutations.get(2)).isEqualTo(expectedLeftDelete); // 验证第三个变更操作等于期望的左表Delete
    assertThat(mutations.get(3)).isEqualTo(expectedRightDelete); // 验证第四个变更操作等于期望的右表Delete

    verify(connection).close(); // 验证连接被关闭
  }

  @Test // 标记为测试方法
  public void mutate_ForMixOfRegularTableAndVirtualTable_ShouldHandleBothCorrectly() // 测试对普通表和虚拟表混合执行Mutate操作时应正确处理两种表
      throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段注释
    VirtualTableInfo virtualTableInfo = createVirtualTableInfo(VirtualTableJoinType.INNER); // 创建内连接虚拟表信息
    when(virtualTableInfoManager.getVirtualTableInfo(NAMESPACE, TABLE)) // 模拟获取虚拟表信息
        .thenReturn(virtualTableInfo); // 返回虚拟表信息
    when(virtualTableInfoManager.getVirtualTableInfo("regular_ns", "regular_table")) // 模拟获取普通表虚拟表信息
        .thenReturn(null); // 返回null表示不是虚拟表
    when(tableMetadataManager.getTableMetadata("left_ns", "left_table")) // 模拟获取左表元数据
        .thenReturn(createLeftSourceTableMetadata()); // 返回左源表元数据
    when(tableMetadataManager.getTableMetadata("right_ns", "right_table")) // 模拟获取右表元数据
        .thenReturn(createRightSourceTableMetadata()); // 返回右源表元数据
    when(jdbcService.mutate(any(), any())).thenReturn(true); // 模拟JdbcService的mutate方法返回true

    // Regular table put // 普通表Put操作
    Put regularPut = // 创建普通表Put操作对象
        Put.newBuilder() // 使用构建器模式
            .namespace("regular_ns") // 设置普通表命名空间
            .table("regular_table") // 设置普通表表名
            .partitionKey(Key.ofText("pk1", "regular_val")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "regular_ck")) // 设置聚类键
            .textValue("col1", "value1") // 设置列值
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建普通表Put对象

    // Virtual table put // 虚拟表Put操作
    Put virtualPut = // 创建虚拟表Put操作对象
        Put.newBuilder() // 使用构建器模式
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .textValue("left_col1", "left_val1") // 设置左表列值
            .textValue("right_col1", "right_val1") // 设置右表列值
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建虚拟表Put对象

    // Act // 执行阶段注释
    jdbcDatabase.mutate(Arrays.asList(regularPut, virtualPut)); // 执行Mutate操作

    // Assert // 验证阶段注释
    Put expectedRegularPut = // 创建期望的普通表Put对象
        Put.newBuilder() // 使用构建器模式
            .namespace("regular_ns") // 设置普通表命名空间
            .table("regular_table") // 设置普通表表名
            .partitionKey(Key.ofText("pk1", "regular_val")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "regular_ck")) // 设置聚类键
            .textValue("col1", "value1") // 设置列值
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建期望的普通表Put对象

    Put expectedLeftPut = // 创建期望的左表Put对象
        Put.newBuilder() // 使用构建器模式
            .namespace("left_ns") // 设置左表命名空间
            .table("left_table") // 设置左表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .textValue("left_col1", "left_val1") // 设置左表列值
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建期望的左表Put对象

    Put expectedRightPut = // 创建期望的右表Put对象
        Put.newBuilder() // 使用构建器模式
            .namespace("right_ns") // 设置右表命名空间
            .table("right_table") // 设置右表表名
            .partitionKey(Key.ofText("pk1", "val1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ck_val1")) // 设置聚类键
            .textValue("right_col1", "right_val1") // 设置右表列值
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .build(); // 构建期望的右表Put对象

    @SuppressWarnings("unchecked") // 抑制类型转换警告
    ArgumentCaptor<List<Mutation>> mutationsCaptor = ArgumentCaptor.forClass(List.class); // 创建参数捕获器
    verify(jdbcService).mutate(mutationsCaptor.capture(), any()); // 验证JdbcService的mutate方法被调用并捕获参数

    List<Mutation> mutations = mutationsCaptor.getValue(); // 获取捕获的参数值
    // 1 regular Put + 2 virtual Puts (from virtual Put divided) = 3 mutations // 1个普通Put + 2个虚拟Put（来自虚拟Put拆分）= 3个变更操作
    assertThat(mutations).hasSize(3); // 验证变更操作列表大小为3
    assertThat(mutations.get(0)).isEqualTo(expectedRegularPut); // 验证第一个变更操作等于期望的普通表Put
    assertThat(mutations.get(1)).isEqualTo(expectedLeftPut); // 验证第二个变更操作等于期望的左表Put
    assertThat(mutations.get(2)).isEqualTo(expectedRightPut); // 验证第三个变更操作等于期望的右表Put

    verify(connection).close(); // 验证连接被关闭
  }

  private VirtualTableInfo createVirtualTableInfo(VirtualTableJoinType joinType) { // 创建虚拟表信息的辅助方法
    return new VirtualTableInfo() { // 返回VirtualTableInfo匿名实现
      @Override // 重写方法
      public String getNamespaceName() { // 获取命名空间名称
        return NAMESPACE; // 返回测试用命名空间
      }

      @Override // 重写方法
      public String getTableName() { // 获取表名称
        return TABLE; // 返回测试用表名
      }

      @Override // 重写方法
      public String getLeftSourceNamespaceName() { // 获取左源表命名空间名称
        return "left_ns"; // 返回左源表命名空间
      }

      @Override // 重写方法
      public String getLeftSourceTableName() { // 获取左源表名称
        return "left_table"; // 返回左源表名称
      }

      @Override // 重写方法
      public String getRightSourceNamespaceName() { // 获取右源表命名空间名称
        return "right_ns"; // 返回右源表命名空间
      }

      @Override // 重写方法
      public String getRightSourceTableName() { // 获取右源表名称
        return "right_table"; // 返回右源表名称
      }

      @Override // 重写方法
      public VirtualTableJoinType getJoinType() { // 获取连接类型
        return joinType; // 返回传入的连接类型
      }
    };
  }

  private TableMetadata createLeftSourceTableMetadata() { // 创建左源表元数据的辅助方法
    return TableMetadata.newBuilder() // 使用构建器模式
        .addColumn("pk1", DataType.TEXT) // 添加分区键列
        .addColumn("ck1", DataType.TEXT) // 添加聚类键列
        .addColumn("ck2", DataType.INT) // 添加聚类键列
        .addColumn("left_col1", DataType.TEXT) // 添加左表列
        .addColumn("left_col2", DataType.INT) // 添加左表列
        .addColumn("left_col3", DataType.BIGINT) // 添加左表列
        .addPartitionKey("pk1") // 添加分区键
        .addClusteringKey("ck1") // 添加聚类键
        .addClusteringKey("ck2") // 添加聚类键
        .build(); // 构建左源表元数据
  }

  private TableMetadata createRightSourceTableMetadata() { // 创建右源表元数据的辅助方法
    return TableMetadata.newBuilder() // 使用构建器模式
        .addColumn("pk1", DataType.TEXT) // 添加分区键列
        .addColumn("ck1", DataType.TEXT) // 添加聚类键列
        .addColumn("ck2", DataType.INT) // 添加聚类键列
        .addColumn("right_col1", DataType.TEXT) // 添加右表列
        .addColumn("right_col2", DataType.INT) // 添加右表列
        .addColumn("right_col3", DataType.DOUBLE) // 添加右表列
        .addPartitionKey("pk1") // 添加分区键
        .addClusteringKey("ck1") // 添加聚类键
        .addClusteringKey("ck2") // 添加聚类键
        .build(); // 构建右源表元数据
  }
}