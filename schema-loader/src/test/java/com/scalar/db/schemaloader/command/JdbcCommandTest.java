package com.scalar.db.schemaloader.command;

import static org.mockito.ArgumentMatchers.anyList; // 导入Mockito的anyList匹配器，用于验证方法调用时的任意List参数
import static org.mockito.Mockito.mock; // 导入Mockito的mock方法，用于创建模拟对象
import static org.mockito.Mockito.never; // 导入Mockito的never验证器，用于验证方法从未被调用
import static org.mockito.Mockito.verify; // 导入Mockito的verify方法，用于验证方法调用
import static org.mockito.Mockito.when; // 导入Mockito的when方法，用于设置模拟对象的行为

import com.google.common.collect.ImmutableMap; // 导入Guava的ImmutableMap，用于创建不可变Map
import com.scalar.db.config.DatabaseConfig; // 导入ScalarDB的数据库配置类，包含配置常量
import com.scalar.db.schemaloader.SchemaLoaderException; // 导入SchemaLoader异常类，用于处理模式加载过程中的异常
import com.scalar.db.schemaloader.TableSchema; // 导入表模式类，表示数据库表的结构定义
import java.util.Collections; // 导入Java集合工具类，用于创建空集合
import java.util.Map; // 导入Map接口，用于存储键值对
import java.util.Properties; // 导入Properties类，用于存储配置属性
import org.assertj.core.api.Assertions; // 导入AssertJ断言库，用于编写断言
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，标记测试方法
import picocli.CommandLine.ExitCode; // 导入PicoCLI的退出码枚举，表示命令行执行的退出状态

public class JdbcCommandTest extends StorageSpecificCommandTestBase { // JdbcCommand测试类，继承自存储特定命令测试基类，用于测试JDBC命令的各种操作

  private static final String jdbcUrl = "jdbc_url"; // 测试用的JDBC连接URL常量
  private static final String user = "user"; // 测试用的数据库用户名常量
  private static final String password = "cosmos_key"; // 测试用的数据库密码常量
  private static final String schemaFile = "path_to_file"; // 测试用的模式文件路径常量

  @Override // 重写父类方法，提供具体的JDBC命令实例
  protected StorageSpecificCommand getCommand() { // 获取JDBC命令实例的方法，用于测试
    return new JdbcCommand(); // 返回新的JdbcCommand对象
  }

  @Test // 标记为测试方法
  public void
      call_WithProperArgumentsForCreatingTablesWithTransactionTableSchema_ShouldCallCreateTableProperly() // 测试方法：使用正确参数创建包含事务表模式的表时，应正确调用创建表方法
          throws SchemaLoaderException { // 可能抛出SchemaLoader异常
    // Arrange // 测试准备阶段
    Map<String, String> options = Collections.emptyMap(); // 创建空的选项Map，用于传递给SchemaParser

    TableSchema tableSchema = mock(TableSchema.class); // 创建TableSchema的模拟对象
    when(tableSchema.isTransactionTable()).thenReturn(true); // 设置模拟对象的行为：isTransactionTable返回true，表示这是事务表
    when(parser.parse()).thenReturn(Collections.singletonList(tableSchema)); // 设置模拟解析器解析后返回包含该表模式的列表

    Properties properties = new Properties(); // 创建Properties对象用于存储数据库配置
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, jdbcUrl); // 设置JDBC连接URL
    properties.setProperty(DatabaseConfig.USERNAME, user); // 设置数据库用户名
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置数据库密码
    properties.setProperty(DatabaseConfig.STORAGE, "jdbc"); // 设置存储类型为jdbc

    // Act // 测试执行阶段
    commandLine.execute("-j", jdbcUrl, "-u", user, "-p", password, "-f", schemaFile); // 执行命令行，传入JDBC URL、用户名、密码和模式文件参数

    // Assert // 测试断言阶段
    verify(command).getSchemaParser(options); // 验证调用了获取SchemaParser的方法
    verify(parser).parse(); // 验证调了解析器的方法
    verify(command).getSchemaOperator(properties); // 验证调用了获取SchemaOperator的方法
    verify(operator).createTables(anyList()); // 验证调用了创建表的方法
    verify(operator).createCoordinatorTables(options); // 验证调用了创建协调器表的方法（因为这是事务表）
  }

  @Test // 标记为测试方法
  public void
      call_WithProperArgumentsForCreatingTablesWithNonTransactionTableSchema_ShouldCallCreateTableProperly() // 测试方法：使用正确参数创建包含非事务表模式的表时，应正确调用创建表方法
          throws SchemaLoaderException { // 可能抛出SchemaLoader异常
    // Arrange // 测试准备阶段
    Map<String, String> options = Collections.emptyMap(); // 创建空的选项Map

    TableSchema tableSchema = mock(TableSchema.class); // 创建TableSchema的模拟对象
    when(tableSchema.isTransactionTable()).thenReturn(false); // 设置模拟对象的行为：isTransactionTable返回false，表示这不是事务表
    when(parser.parse()).thenReturn(Collections.singletonList(tableSchema)); // 设置模拟解析器解析后返回包含该表模式的列表

    Properties properties = new Properties(); // 创建Properties对象用于存储数据库配置
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, jdbcUrl); // 设置JDBC连接URL
    properties.setProperty(DatabaseConfig.USERNAME, user); // 设置数据库用户名
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置数据库密码
    properties.setProperty(DatabaseConfig.STORAGE, "jdbc"); // 设置存储类型为jdbc

    // Act // 测试执行阶段
    commandLine.execute("-j", jdbcUrl, "-u", user, "-p", password, "-f", schemaFile); // 执行命令行，传入JDBC URL、用户名、密码和模式文件参数

    // Assert // 测试断言阶段
    verify(command).getSchemaParser(options); // 验证调用了获取SchemaParser的方法
    verify(parser).parse(); // 验证调了解析器的方法
    verify(command).getSchemaOperator(properties); // 验证调用了获取SchemaOperator的方法
    verify(operator).createTables(anyList()); // 验证调用了创建表的方法
    verify(operator, never()).createCoordinatorTables(options); // 验证从未调用创建协调器表的方法（因为这不是事务表）
  }

  @Test // 标记为测试方法
  public void
      call_WithProperArgumentsForDeletingTablesWithTransactionTableSchema_ShouldCallDeleteTablesProperly() // 测试方法：使用正确参数删除包含事务表模式的表时，应正确调用删除表方法
          throws SchemaLoaderException { // 可能抛出SchemaLoader异常
    // Arrange // 测试准备阶段
    TableSchema tableSchema = mock(TableSchema.class); // 创建TableSchema的模拟对象
    when(tableSchema.isTransactionTable()).thenReturn(true); // 设置模拟对象的行为：isTransactionTable返回true，表示这是事务表
    when(parser.parse()).thenReturn(Collections.singletonList(tableSchema)); // 设置模拟解析器解析后返回包含该表模式的列表

    Properties properties = new Properties(); // 创建Properties对象用于存储数据库配置
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, jdbcUrl); // 设置JDBC连接URL
    properties.setProperty(DatabaseConfig.USERNAME, user); // 设置数据库用户名
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置数据库密码
    properties.setProperty(DatabaseConfig.STORAGE, "jdbc"); // 设置存储类型为jdbc

    // Act // 测试执行阶段
    commandLine.execute("-j", jdbcUrl, "-u", user, "-p", password, "-f", schemaFile, "-D"); // 执行命令行，传入JDBC URL、用户名、密码、模式文件和删除标志参数

    // Assert // 测试断言阶段
    verify(command).getSchemaParser(Collections.emptyMap()); // 验证调用了获取SchemaParser的方法，传入空Map
    verify(parser).parse(); // 验证调了解析器的方法
    verify(command).getSchemaOperator(properties); // 验证调用了获取SchemaOperator的方法
    verify(operator).deleteTables(anyList()); // 验证调用了删除表的方法
    verify(operator).dropCoordinatorTables(); // 验证调用了删除协调器表的方法（因为这是事务表）
  }

  @Test // 标记为测试方法
  public void
      call_WithProperArgumentsForDeletingTablesWithNonTransactionTableSchema_ShouldCallDeleteTablesProperly() // 测试方法：使用正确参数删除包含非事务表模式的表时，应正确调用删除表方法
          throws SchemaLoaderException { // 可能抛出SchemaLoader异常
    // Arrange // 测试准备阶段
    TableSchema tableSchema = mock(TableSchema.class); // 创建TableSchema的模拟对象
    when(tableSchema.isTransactionTable()).thenReturn(false); // 设置模拟对象的行为：isTransactionTable返回false，表示这不是事务表
    when(parser.parse()).thenReturn(Collections.singletonList(tableSchema)); // 设置模拟解析器解析后返回包含该表模式的列表

    Properties properties = new Properties(); // 创建Properties对象用于存储数据库配置
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, jdbcUrl); // 设置JDBC连接URL
    properties.setProperty(DatabaseConfig.USERNAME, user); // 设置数据库用户名
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置数据库密码
    properties.setProperty(DatabaseConfig.STORAGE, "jdbc"); // 设置存储类型为jdbc

    // Act // 测试执行阶段
    commandLine.execute("-j", jdbcUrl, "-u", user, "-p", password, "-f", schemaFile, "-D"); // 执行命令行，传入JDBC URL、用户名、密码、模式文件和删除标志参数

    // Assert // 测试断言阶段
    verify(command).getSchemaParser(Collections.emptyMap()); // 验证调用了获取SchemaParser的方法，传入空Map
    verify(parser).parse(); // 验证调了解析器的方法
    verify(command).getSchemaOperator(properties); // 验证调用了获取SchemaOperator的方法
    verify(operator).deleteTables(anyList()); // 验证调用了删除表的方法
    verify(operator, never()).dropCoordinatorTables(); // 验证从未调用删除协调器表的方法（因为这不是事务表）
  }

  @Test // 标记为测试方法
  public void
      call_ProperArgumentsForRepairingTablesGivenWithNonTransactionTableSchema_ShouldCallRepairTablesProperly() // 测试方法：使用正确参数修复包含非事务表模式的表时，应正确调用修复表方法
          throws SchemaLoaderException { // 可能抛出SchemaLoader异常
    callProperArgumentsForRepairingTables(false); // 调用辅助方法，传入false表示非事务表
  }

  @Test // 标记为测试方法
  public void
      call_ProperArgumentsForRepairingTablesGivenWithTransactionTableSchema_ShouldCallRepairTablesProperly() // 测试方法：使用正确参数修复包含事务表模式的表时，应正确调用修复表方法
          throws SchemaLoaderException { // 可能抛出SchemaLoader异常
    callProperArgumentsForRepairingTables(true); // 调用辅助方法，传入true表示事务表
  }

  private void callProperArgumentsForRepairingTables(boolean hasTransactionTables) // 私有辅助方法：测试修复表的通用逻辑，参数表示是否包含事务表
      throws SchemaLoaderException { // 可能抛出SchemaLoader异常
    // Arrange // 测试准备阶段
    Map<String, String> options = ImmutableMap.of(); // 创建空的不可变Map作为选项

    TableSchema tableSchema = mock(TableSchema.class); // 创建TableSchema的模拟对象
    if (hasTransactionTables) { // 如果包含事务表
      when(tableSchema.isTransactionTable()).thenReturn(true); // 设置模拟对象的行为：isTransactionTable返回true
    } else { // 如果不包含事务表
      when(tableSchema.isTransactionTable()).thenReturn(false); // 设置模拟对象的行为：isTransactionTable返回false
    }
    when(parser.parse()).thenReturn(Collections.singletonList(tableSchema)); // 设置模拟解析器解析后返回包含该表模式的列表

    Properties properties = new Properties(); // 创建Properties对象用于存储数据库配置
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, jdbcUrl); // 设置JDBC连接URL
    properties.setProperty(DatabaseConfig.USERNAME, user); // 设置数据库用户名
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置数据库密码
    properties.setProperty(DatabaseConfig.STORAGE, "jdbc"); // 设置存储类型为jdbc

    // Act // 测试执行阶段
    commandLine.execute( // 执行命令行
        "-j", jdbcUrl, "-u", user, "-p", password, "-f", schemaFile, "--repair-all"); // 传入JDBC URL、用户名、密码、模式文件和修复所有标志参数

    // Assert // 测试断言阶段
    verify(command).getSchemaParser(options); // 验证调用了获取SchemaParser的方法
    verify(parser).parse(); // 验证调了解析器的方法
    verify(command).getSchemaOperator(properties); // 验证调用了获取SchemaOperator的方法
    verify(operator).repairTables(anyList()); // 验证调用了修复表的方法
    if (hasTransactionTables) { // 如果包含事务表
      verify(operator).repairCoordinatorTables(options); // 验证调用了修复协调器表的方法
    } else { // 如果不包含事务表
      verify(operator, never()).repairCoordinatorTables(options); // 验证从未调用修复协调器表的方法
    }
  }

  @Test // 标记为测试方法
  public void call_WithProperArgumentsForAlteringTables_ShouldCallAlterTablesProperly() // 测试方法：使用正确参数修改表时，应正确调用修改表方法
      throws SchemaLoaderException { // 可能抛出SchemaLoader异常
    // Arrange // 测试准备阶段
    Map<String, String> options = ImmutableMap.of(); // 创建空的不可变Map作为选项
    TableSchema tableSchema = mock(TableSchema.class); // 创建TableSchema的模拟对象
    when(parser.parse()).thenReturn(Collections.singletonList(tableSchema)); // 设置模拟解析器解析后返回包含该表模式的列表

    Properties properties = new Properties(); // 创建Properties对象用于存储数据库配置
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, jdbcUrl); // 设置JDBC连接URL
    properties.setProperty(DatabaseConfig.USERNAME, user); // 设置数据库用户名
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置数据库密码
    properties.setProperty(DatabaseConfig.STORAGE, "jdbc"); // 设置存储类型为jdbc

    // Act // 测试执行阶段
    commandLine.execute("-j", jdbcUrl, "-u", user, "-p", password, "-f", schemaFile, "--alter"); // 执行命令行，传入JDBC URL、用户名、密码、模式文件和修改标志参数

    // Assert // 测试断言阶段
    verify(command).getSchemaParser(Collections.emptyMap()); // 验证调用了获取SchemaParser的方法，传入空Map
    verify(parser).parse(); // 验证调了解析器的方法
    verify(command).getSchemaOperator(properties); // 验证调用了获取SchemaOperator的方法
    verify(operator).alterTables(Collections.singletonList(tableSchema), options); // 验证调用了修改表的方法，传入表模式和选项
  }

  @Test // 标记为测试方法
  public void call_MissingSchemaFile_ShouldExitWithErrorCode() { // 测试方法：缺少模式文件参数时，应以错误码退出
    // Arrange // 测试准备阶段（无准备内容）

    // Act // 测试执行阶段
    int exitCode = commandLine.execute("-j", jdbcUrl, "-u", user, "-p", password); // 执行命令行，只传入JDBC URL、用户名和密码，缺少模式文件参数

    // Assert // 测试断言阶段
    Assertions.assertThat(exitCode).isEqualTo(ExitCode.USAGE); // 验证退出码为USAGE（使用错误）
    Assertions.assertThat(stringWriter.toString()) // 验证输出字符串
        .contains("Missing required option: '--schema-file=<schemaFile>'"); // 包含缺少必需选项的错误信息
  }
}
