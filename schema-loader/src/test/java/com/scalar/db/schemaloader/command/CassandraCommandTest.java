package com.scalar.db.schemaloader.command; // 声明包名，该类属于schemaloader的command子包

import static org.mockito.ArgumentMatchers.anyList; // 导入Mockito的anyList匹配器，用于验证方法调用时的任意列表参数
import static org.mockito.Mockito.mock; // 导入Mockito的mock方法，用于创建模拟对象
import static org.mockito.Mockito.never; // 导入Mockito的never验证器，用于验证方法从未被调用
import static org.mockito.Mockito.verify; // 导入Mockito的verify方法，用于验证模拟对象的调用行为
import static org.mockito.Mockito.when; // 导入Mockito的when方法，用于设置模拟对象的行为

import com.google.common.collect.ImmutableMap; // 导入Google Guava的ImmutableMap，用于创建不可变Map
import com.scalar.db.config.DatabaseConfig; // 导入ScalarDB的数据库配置类
import com.scalar.db.schemaloader.SchemaLoaderException; // 导入SchemaLoader异常类，用于处理schema加载过程中的异常
import com.scalar.db.schemaloader.TableSchema; // 导入TableSchema类，表示表的schema定义
import com.scalar.db.storage.cassandra.CassandraAdmin; // 导入CassandraAdmin类，用于Cassandra特定的管理操作
import java.util.Collections; // 导入Java的Collections工具类
import java.util.Map; // 导入Java的Map接口
import java.util.Properties; // 导入Java的Properties类，用于存储配置属性
import org.assertj.core.api.Assertions; // 导入AssertJ断言库，用于编写更易读的断言
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import picocli.CommandLine.ExitCode; // 导入Picocli的ExitCode枚举，表示命令行程序的退出码

public class CassandraCommandTest extends StorageSpecificCommandTestBase { // 测试类，用于测试CassandraCommand的各种命令行操作，继承自StorageSpecificCommandTestBase基类

  private static final String host = "cassandra"; // 定义测试用的Cassandra主机地址常量
  private static final String port = "9042"; // 定义测试用的Cassandra端口号常量
  private static final String user = "user"; // 定义测试用的用户名常量
  private static final String password = "password"; // 定义测试用的密码常量
  private static final String replicationStrategy = "SimpleStrategy"; // 定义测试用的复制策略常量，SimpleStrategy是Cassandra的简单复制策略
  private static final String compactionStrategy = "LCS"; // 定义测试用的压缩策略常量，LCS表示Leveled Compaction Strategy
  private static final String replicationFactor = "1"; // 定义测试用的复制因子常量，表示数据副本数为1
  private static final String schemaFile = "path_to_file"; // 定义测试用的schema文件路径常量

  @Override // 重写父类方法注解
  protected StorageSpecificCommand getCommand() { // 重写父类的getCommand方法，用于获取具体的命令实例
    return new CassandraCommand(); // 返回一个新的CassandraCommand实例
  }

  @Test // 标记为测试方法
  public void
      call_ProperArgumentsForCreatingTablesGivenWithTransactionTableSchema_ShouldCallCreateTablesProperly() // 测试方法名，验证当给定事务表schema时，使用正确的参数创建表应该正确调用createTables方法
          throws SchemaLoaderException { // 声明可能抛出SchemaLoaderException异常
    // Arrange // 测试准备阶段注释
    Map<String, String> options = // 创建选项Map，用于存储Cassandra特定的配置选项
        ImmutableMap.<String, String>builder() // 使用ImmutableMap构建器创建不可变Map
            .put(CassandraAdmin.REPLICATION_STRATEGY, replicationStrategy) // 添加复制策略选项
            .put(CassandraAdmin.COMPACTION_STRATEGY, compactionStrategy) // 添加压缩策略选项
            .put(CassandraAdmin.REPLICATION_FACTOR, replicationFactor) // 添加复制因子选项
            .build(); // 构建不可变Map

    TableSchema tableSchema = mock(TableSchema.class); // 创建TableSchema的模拟对象
    when(tableSchema.isTransactionTable()).thenReturn(true); // 设置模拟对象的行为，当调用isTransactionTable方法时返回true，表示这是一个事务表
    when(parser.parse()).thenReturn(Collections.singletonList(tableSchema)); // 设置parser模拟对象的行为，当调用parse方法时返回包含tableSchema的列表

    Properties properties = new Properties(); // 创建Properties对象用于存储数据库配置
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, host); // 设置Cassandra的连接点（主机地址）
    properties.setProperty(DatabaseConfig.CONTACT_PORT, port); // 设置Cassandra的连接端口
    properties.setProperty(DatabaseConfig.USERNAME, user); // 设置数据库用户名
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置数据库密码
    properties.setProperty(DatabaseConfig.STORAGE, "cassandra"); // 设置存储类型为cassandra

    // Act // 测试执行阶段注释
    commandLine.execute( // 执行命令行命令
        "-h", // 指定主机地址参数
        host, // 主机地址值
        "-P", // 指定端口参数
        port, // 端口值
        "-u", // 指定用户名参数
        user, // 用户名值
        "-p", // 指定密码参数
        password, // 密码值
        "-n", // 指定网络策略（复制策略）参数
        replicationStrategy, // 复制策略值
        "-c", // 指定压缩策略参数
        compactionStrategy, // 压缩策略值
        "-R", // 指定复制因子参数
        replicationFactor, // 复制因子值
        "-f", // 指定schema文件路径参数
        schemaFile); // schema文件路径值

    // Assert // 测试断言阶段注释
    verify(command).getSchemaParser(options); // 验证command对象的getSchemaParser方法被调用，且参数为options
    verify(parser).parse(); // 验证parser对象的parse方法被调用
    verify(command).getSchemaOperator(properties); // 验证command对象的getSchemaOperator方法被调用，且参数为properties
    verify(operator).createTables(anyList()); // 验证operator对象的createTables方法被调用，参数为任意列表
    verify(operator).createCoordinatorTables(options); // 验证operator对象的createCoordinatorTables方法被调用，因为这是事务表，需要创建协调器表
  }

  @Test // 标记为测试方法
  public void
      call_ProperArgumentsForCreatingTablesGivenWithNonTransactionTableSchema_ShouldCallCreateTablesProperly() // 测试方法名，验证当给定非事务表schema时，使用正确的参数创建表应该正确调用createTables方法
          throws SchemaLoaderException { // 声明可能抛出SchemaLoaderException异常
    // Arrange // 测试准备阶段注释
    Map<String, String> options = // 创建选项Map，用于存储Cassandra特定的配置选项
        ImmutableMap.<String, String>builder() // 使用ImmutableMap构建器创建不可变Map
            .put(CassandraAdmin.REPLICATION_STRATEGY, replicationStrategy) // 添加复制策略选项
            .put(CassandraAdmin.COMPACTION_STRATEGY, compactionStrategy) // 添加压缩策略选项
            .put(CassandraAdmin.REPLICATION_FACTOR, replicationFactor) // 添加复制因子选项
            .build(); // 构建不可变Map

    TableSchema tableSchema = mock(TableSchema.class); // 创建TableSchema的模拟对象
    when(tableSchema.isTransactionTable()).thenReturn(false); // 设置模拟对象的行为，当调用isTransactionTable方法时返回false，表示这不是一个事务表
    when(parser.parse()).thenReturn(Collections.singletonList(tableSchema)); // 设置parser模拟对象的行为，当调用parse方法时返回包含tableSchema的列表

    Properties properties = new Properties(); // 创建Properties对象用于存储数据库配置
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, host); // 设置Cassandra的连接点（主机地址）
    properties.setProperty(DatabaseConfig.CONTACT_PORT, port); // 设置Cassandra的连接端口
    properties.setProperty(DatabaseConfig.USERNAME, user); // 设置数据库用户名
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置数据库密码
    properties.setProperty(DatabaseConfig.STORAGE, "cassandra"); // 设置存储类型为cassandra

    // Act // 测试执行阶段注释
    commandLine.execute( // 执行命令行命令
        "-h", // 指定主机地址参数
        host, // 主机地址值
        "-P", // 指定端口参数
        port, // 端口值
        "-u", // 指定用户名参数
        user, // 用户名值
        "-p", // 指定密码参数
        password, // 密码值
        "-n", // 指定网络策略（复制策略）参数
        replicationStrategy, // 复制策略值
        "-c", // 指定压缩策略参数
        compactionStrategy, // 压缩策略值
        "-R", // 指定复制因子参数
        replicationFactor, // 复制因子值
        "-f", // 指定schema文件路径参数
        schemaFile); // schema文件路径值

    // Assert // 测试断言阶段注释
    verify(command).getSchemaParser(options); // 验证command对象的getSchemaParser方法被调用，且参数为options
    verify(parser).parse(); // 验证parser对象的parse方法被调用
    verify(command).getSchemaOperator(properties); // 验证command对象的getSchemaOperator方法被调用，且参数为properties
    verify(operator).createTables(anyList()); // 验证operator对象的createTables方法被调用，参数为任意列表
    verify(operator, never()).createCoordinatorTables(options); // 验证operator对象的createCoordinatorTables方法从未被调用，因为这不是事务表
  }

  @Test // 标记为测试方法
  public void
      call_WithProperArgumentsForDeletingTablesWithTransactionTableSchema_ShouldCallDeleteTablesProperly() // 测试方法名，验证当给定事务表schema时，使用正确的参数删除表应该正确调用deleteTables方法
          throws SchemaLoaderException { // 声明可能抛出SchemaLoaderException异常
    // Arrange // 测试准备阶段注释
    TableSchema tableSchema = mock(TableSchema.class); // 创建TableSchema的模拟对象
    when(tableSchema.isTransactionTable()).thenReturn(true); // 设置模拟对象的行为，当调用isTransactionTable方法时返回true，表示这是一个事务表
    when(parser.parse()).thenReturn(Collections.singletonList(tableSchema)); // 设置parser模拟对象的行为，当调用parse方法时返回包含tableSchema的列表

    Properties properties = new Properties(); // 创建Properties对象用于存储数据库配置
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, host); // 设置Cassandra的连接点（主机地址）
    properties.setProperty(DatabaseConfig.CONTACT_PORT, port); // 设置Cassandra的连接端口
    properties.setProperty(DatabaseConfig.USERNAME, user); // 设置数据库用户名
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置数据库密码
    properties.setProperty(DatabaseConfig.STORAGE, "cassandra"); // 设置存储类型为cassandra

    // Act // 测试执行阶段注释
    commandLine.execute("-h", host, "-P", port, "-u", user, "-p", password, "-f", schemaFile, "-D"); // 执行命令行命令，-D表示删除操作

    // Assert // 测试断言阶段注释
    verify(command).getSchemaParser(Collections.emptyMap()); // 验证command对象的getSchemaParser方法被调用，参数为空Map
    verify(parser).parse(); // 验证parser对象的parse方法被调用
    verify(command).getSchemaOperator(properties); // 验证command对象的getSchemaOperator方法被调用，且参数为properties
    verify(operator).deleteTables(anyList()); // 验证operator对象的deleteTables方法被调用，参数为任意列表
    verify(operator).dropCoordinatorTables(); // 验证operator对象的dropCoordinatorTables方法被调用，因为这是事务表，需要删除协调器表
  }

  @Test // 标记为测试方法
  public void
      call_WithProperArgumentsForDeletingTablesWithNonTransactionTableSchema_ShouldCallDeleteTablesProperly() // 测试方法名，验证当给定非事务表schema时，使用正确的参数删除表应该正确调用deleteTables方法
          throws SchemaLoaderException { // 声明可能抛出SchemaLoaderException异常
    // Arrange // 测试准备阶段注释
    TableSchema tableSchema = mock(TableSchema.class); // 创建TableSchema的模拟对象
    when(tableSchema.isTransactionTable()).thenReturn(false); // 设置模拟对象的行为，当调用isTransactionTable方法时返回false，表示这不是一个事务表
    when(parser.parse()).thenReturn(Collections.singletonList(tableSchema)); // 设置parser模拟对象的行为，当调用parse方法时返回包含tableSchema的列表

    Properties properties = new Properties(); // 创建Properties对象用于存储数据库配置
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, host); // 设置Cassandra的连接点（主机地址）
    properties.setProperty(DatabaseConfig.CONTACT_PORT, port); // 设置Cassandra的连接端口
    properties.setProperty(DatabaseConfig.USERNAME, user); // 设置数据库用户名
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置数据库密码
    properties.setProperty(DatabaseConfig.STORAGE, "cassandra"); // 设置存储类型为cassandra

    // Act // 测试执行阶段注释
    commandLine.execute("-h", host, "-P", port, "-u", user, "-p", password, "-f", schemaFile, "-D"); // 执行命令行命令，-D表示删除操作

    // Assert // 测试断言阶段注释
    verify(command).getSchemaParser(Collections.emptyMap()); // 验证command对象的getSchemaParser方法被调用，参数为空Map
    verify(parser).parse(); // 验证parser对象的parse方法被调用
    verify(command).getSchemaOperator(properties); // 验证command对象的getSchemaOperator方法被调用，且参数为properties
    verify(operator).deleteTables(anyList()); // 验证operator对象的deleteTables方法被调用，参数为任意列表
    verify(operator, never()).dropCoordinatorTables(); // 验证operator对象的dropCoordinatorTables方法从未被调用，因为这不是事务表
  }

  @Test // 标记为测试方法
  public void
      call_ProperArgumentsForRepairingTablesGivenWithNonTransactionTableSchema_ShouldCallRepairTablesProperly() // 测试方法名，验证当给定非事务表schema时，使用正确的参数修复表应该正确调用repairTables方法
          throws SchemaLoaderException { // 声明可能抛出SchemaLoaderException异常
    callProperArgumentsForRepairingTables(false); // 调用辅助方法，参数false表示非事务表
  }

  @Test // 标记为测试方法
  public void
      call_ProperArgumentsForRepairingTablesGivenWithTransactionTableSchema_ShouldCallRepairTablesProperly() // 测试方法名，验证当给定事务表schema时，使用正确的参数修复表应该正确调用repairTables方法
          throws SchemaLoaderException { // 声明可能抛出SchemaLoaderException异常
    callProperArgumentsForRepairingTables(true); // 调用辅助方法，参数true表示事务表
  }

  private void callProperArgumentsForRepairingTables(boolean hasTransactionTables) // 私有辅助方法，用于测试修复表的逻辑，参数hasTransactionTables表示是否包含事务表
      throws SchemaLoaderException { // 声明可能抛出SchemaLoaderException异常
    // Arrange // 测试准备阶段注释
    Map<String, String> options = ImmutableMap.of(); // 创建空的不可变Map，用于存储Cassandra特定的配置选项

    TableSchema tableSchema = mock(TableSchema.class); // 创建TableSchema的模拟对象
    if (hasTransactionTables) { // 如果包含事务表
      when(tableSchema.isTransactionTable()).thenReturn(true); // 设置模拟对象的行为，当调用isTransactionTable方法时返回true
    } else { // 如果不包含事务表
      when(tableSchema.isTransactionTable()).thenReturn(false); // 设置模拟对象的行为，当调用isTransactionTable方法时返回false
    }
    when(parser.parse()).thenReturn(Collections.singletonList(tableSchema)); // 设置parser模拟对象的行为，当调用parse方法时返回包含tableSchema的列表

    Properties properties = new Properties(); // 创建Properties对象用于存储数据库配置
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, host); // 设置Cassandra的连接点（主机地址）
    properties.setProperty(DatabaseConfig.CONTACT_PORT, port); // 设置Cassandra的连接端口
    properties.setProperty(DatabaseConfig.USERNAME, user); // 设置数据库用户名
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置数据库密码
    properties.setProperty(DatabaseConfig.STORAGE, "cassandra"); // 设置存储类型为cassandra

    // Act // 测试执行阶段注释
    commandLine.execute( // 执行命令行命令
        "-h", // 指定主机地址参数
        host, // 主机地址值
        "-P", // 指定端口参数
        port, // 端口值
        "-u", // 指定用户名参数
        user, // 用户名值
        "-p", // 指定密码参数
        password, // 密码值
        "-f", // 指定schema文件路径参数
        schemaFile, // schema文件路径值
        "--repair-all"); // 指定修复所有表的参数

    // Assert // 测试断言阶段注释
    verify(command).getSchemaParser(options); // 验证command对象的getSchemaParser方法被调用，且参数为options
    verify(parser).parse(); // 验证parser对象的parse方法被调用
    verify(command).getSchemaOperator(properties); // 验证command对象的getSchemaOperator方法被调用，且参数为properties
    verify(operator).repairTables(anyList()); // 验证operator对象的repairTables方法被调用，参数为任意列表
    if (hasTransactionTables) { // 如果包含事务表
      verify(operator).repairCoordinatorTables(options); // 验证operator对象的repairCoordinatorTables方法被调用
    } else { // 如果不包含事务表
      verify(operator, never()).repairCoordinatorTables(options); // 验证operator对象的repairCoordinatorTables方法从未被调用
    }
  }

  @Test // 标记为测试方法
  public void call_ProperArgumentsForAlteringTables_ShouldCallAlterTablesProperly() // 测试方法名，验证使用正确的参数修改表应该正确调用alterTables方法
      throws SchemaLoaderException { // 声明可能抛出SchemaLoaderException异常
    // Arrange // 测试准备阶段注释
    Map<String, String> options = ImmutableMap.of(); // 创建空的不可变Map，用于存储Cassandra特定的配置选项
    TableSchema tableSchema = mock(TableSchema.class); // 创建TableSchema的模拟对象
    when(parser.parse()).thenReturn(Collections.singletonList(tableSchema)); // 设置parser模拟对象的行为，当调用parse方法时返回包含tableSchema的列表

    Properties properties = new Properties(); // 创建Properties对象用于存储数据库配置
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, host); // 设置Cassandra的连接点（主机地址）
    properties.setProperty(DatabaseConfig.CONTACT_PORT, port); // 设置Cassandra的连接端口
    properties.setProperty(DatabaseConfig.USERNAME, user); // 设置数据库用户名
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置数据库密码
    properties.setProperty(DatabaseConfig.STORAGE, "cassandra"); // 设置存储类型为cassandra

    // Act // 测试执行阶段注释
    commandLine.execute( // 执行命令行命令
        "-h", // 指定主机地址参数
        host, // 主机地址值
        "-P", // 指定端口参数
        port, // 端口值
        "-u", // 指定用户名参数
        user, // 用户名值
        "-p", // 指定密码参数
        password, // 密码值
        "-f", // 指定schema文件路径参数
        schemaFile, // schema文件路径值
        "--alter"); // 指定修改表操作的参数

    // Assert // 测试断言阶段注释
    verify(command).getSchemaParser(options); // 验证command对象的getSchemaParser方法被调用，且参数为options
    verify(parser).parse(); // 验证parser对象的parse方法被调用
    verify(command).getSchemaOperator(properties); // 验证command对象的getSchemaOperator方法被调用，且参数为properties
    verify(operator).alterTables(Collections.singletonList(tableSchema), options); // 验证operator对象的alterTables方法被调用，参数为tableSchema列表和options
  }

  @Test // 标记为测试方法
  public void call_WithInvalidReplicationStrategy_ShouldExitWithErrorCode() { // 测试方法名，验证当使用无效的复制策略时，程序应该以错误码退出
    // Arrange // 测试准备阶段注释
    String replicationStrategy = "InvalidStrategy"; // 定义一个无效的复制策略字符串

    // Act // 测试执行阶段注释
    int exitCode = // 存储命令行执行的退出码
        commandLine.execute( // 执行命令行命令
            "-h", // 指定主机地址参数
            host, // 主机地址值
            "-P", // 指定端口参数
            port, // 端口值
            "-u", // 指定用户名参数
            user, // 用户名值
            "-p", // 指定密码参数
            password, // 密码值
            "-n", // 指定网络策略（复制策略）参数
            replicationStrategy, // 无效的复制策略值
            "-c", // 指定压缩策略参数
            compactionStrategy, // 压缩策略值
            "-R", // 指定复制因子参数
            replicationFactor, // 复制因子值
            "-f", // 指定schema文件路径参数
            schemaFile); // schema文件路径值

    // Assert // 测试断言阶段注释
    Assertions.assertThat(exitCode).isEqualTo(ExitCode.USAGE); // 断言退出码等于USAGE，表示参数使用错误
    Assertions.assertThat(stringWriter.toString()) // 断言stringWriter的输出内容
        .contains("Invalid value for option '--network-strategy'"); // 包含无效网络策略的错误信息
  }

  @Test // 标记为测试方法
  public void call_WithInvalidCompactionStrategy_ShouldExitWithErrorCode() { // 测试方法名，验证当使用无效的压缩策略时，程序应该以错误码退出
    // Arrange // 测试准备阶段注释
    String compactionStrategy = "INVALID"; // 定义一个无效的压缩策略字符串

    // Act // 测试执行阶段注释
    int exitCode = // 存储命令行执行的退出码
        commandLine.execute( // 执行命令行命令
            "-h", // 指定主机地址参数
            host, // 主机地址值
            "-P", // 指定端口参数
            port, // 端口值
            "-u", // 指定用户名参数
            user, // 用户名值
            "-p", // 指定密码参数
            password, // 密码值
            "-n", // 指定网络策略（复制策略）参数
            replicationStrategy, // 复制策略值
            "-c", // 指定压缩策略参数
            compactionStrategy, // 无效的压缩策略值
            "-R", // 指定复制因子参数
            replicationFactor, // 复制因子值
            "-f", // 指定schema文件路径参数
            schemaFile); // schema文件路径值

    // Assert // 测试断言阶段注释
    Assertions.assertThat(exitCode).isEqualTo(ExitCode.USAGE); // 断言退出码等于USAGE，表示参数使用错误
    Assertions.assertThat(stringWriter.toString()) // 断言stringWriter的输出内容
        .contains("Invalid value for option '--compaction-strategy'"); // 包含无效压缩策略的错误信息
  }

  @Test // 标记为测试方法
  public void call_MissingSchemaFile_ShouldExitWithErrorCode() { // 测试方法名，验证当缺少schema文件参数时，程序应该以错误码退出
    // Arrange // 测试准备阶段注释

    // Act // 测试执行阶段注释
    int exitCode = commandLine.execute("-h", host, "-P", port, "-u", user, "-p", password); // 执行命令行命令，缺少schema文件参数

    // Assert // 测试断言阶段注释
    Assertions.assertThat(exitCode).isEqualTo(ExitCode.USAGE); // 断言退出码等于USAGE，表示参数使用错误
    Assertions.assertThat(stringWriter.toString()) // 断言stringWriter的输出内容
        .contains("Missing required option: '--schema-file=<schemaFile>'"); // 包含缺少schema文件参数的错误信息
  }
}
