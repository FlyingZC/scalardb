package com.scalar.db.schemaloader.command; // 声明包名，表示该类属于com.scalar.db.schemaloader.command包，是schema-loader模块中命令处理相关的测试类

import static org.mockito.ArgumentMatchers.anyList; // 导入Mockito的静态方法，用于匹配任意List类型的参数
import static org.mockito.Mockito.mock; // 导入Mockito的静态方法，用于创建模拟对象
import static org.mockito.Mockito.never; // 导入Mockito的静态方法，用于验证某个方法从未被调用
import static org.mockito.Mockito.verify; // 导入Mockito的静态方法，用于验证某个方法是否被调用
import static org.mockito.Mockito.when; // 导入Mockito的静态方法，用于设置模拟对象的行为

import com.google.common.collect.ImmutableMap; // 导入Google Guava的不可变Map类，用于构建不可变的键值对映射
import com.scalar.db.config.DatabaseConfig; // 导入ScalarDB数据库配置类，用于管理数据库连接参数
import com.scalar.db.schemaloader.SchemaLoaderException; // 导入Schema加载器异常类，表示在加载schema时可能发生的错误
import com.scalar.db.schemaloader.TableSchema; // 导入表schema类，用于表示数据库表的结构定义
import com.scalar.db.storage.dynamo.DynamoAdmin; // 导入DynamoDB管理员类，提供DynamoDB特定的管理操作
import com.scalar.db.storage.dynamo.DynamoConfig; // 导入DynamoDB配置类，提供DynamoDB特定的配置项
import java.util.Collections; // 导入Java集合工具类，提供不可修改的集合
import java.util.HashMap; // 导入HashMap类，用于存储键值对的哈希映射
import java.util.List; // 导入List接口，表示有序集合
import java.util.Map; // 导入Map接口，表示键值对映射
import java.util.Properties; // 导入Properties类，用于管理配置属性
import org.assertj.core.api.Assertions; // 导入AssertJ断言库，提供流式的断言API
import org.assertj.core.util.Lists; // 导入AssertJ的Lists工具类，用于创建列表
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import picocli.CommandLine.ExitCode; // 导入Picocli命令行框架的退出码枚举，表示命令执行的状态

public class DynamoCommandTest extends StorageSpecificCommandTestBase { // 定义DynamoCommandTest测试类，继承自StorageSpecificCommandTestBase基类，用于测试DynamoDB特定的命令行功能

  private static final String region = "region"; // 定义静态常量region，表示AWS区域配置值，用于测试
  private static final String user = "aws_access_key"; // 定义静态常量user，表示AWS访问密钥ID，用于测试认证
  private static final String password = "aws_secret_key"; // 定义静态常量password，表示AWS秘密访问密钥，用于测试认证
  private static final String endpointOverride = "endpoint"; // 定义静态常量endpointOverride，表示DynamoDB端点覆盖配置，用于测试自定义端点
  private static final String ru = "10"; // 定义静态常量ru，表示请求单位（Request Unit）配置值，用于设置DynamoDB表的读写容量
  private static final Boolean noScaling = true; // 定义静态常量noScaling，表示禁用自动扩展配置，用于测试固定容量模式
  private static final Boolean noBackup = true; // 定义静态常量noBackup，表示禁用备份配置，用于测试不创建备份的场景
  private static final String schemaFile = "path_to_file"; // 定义静态常量schemaFile，表示schema文件路径，用于测试schema文件加载

  @Override // 重写父类方法注解，表示该方法覆盖了父类的抽象方法
  protected StorageSpecificCommand getCommand() { // 重写getCommand方法，返回一个DynamoCommand实例用于测试
    return new DynamoCommand(); // 创建并返回新的DynamoCommand对象，该对象封装了DynamoDB特定的命令行处理逻辑
  }

  @Test // 标记为JUnit5测试方法，测试使用正确参数创建事务表时的命令执行
  public void // 方法声明开始，测试方法名称描述了测试场景：使用正确参数创建事务表schema时应正确调用createTables方法
      call_WithProperArgumentsForCreatingTablesWithTransactionTableSchema_ShouldCallCreateTablesProperly() // 完整方法名，表示测试当使用正确参数创建包含事务表的schema时，应该正确调用表的创建操作
          throws SchemaLoaderException { // 声明可能抛出SchemaLoaderException异常，表示schema加载过程中可能发生的错误
    // Arrange // 测试准备阶段注释，表示接下来的代码用于设置测试所需的数据和模拟对象
    Map<String, String> options = // 创建options映射，用于存储DynamoDB特定的表创建选项
        ImmutableMap.<String, String>builder() // 使用Google Guava构建器创建不可变Map，确保配置在测试过程中不会被修改
            .put(DynamoAdmin.REQUEST_UNIT, ru) // 添加请求单位配置项，设置DynamoDB表的读写容量为10个单位
            .put(DynamoAdmin.NO_SCALING, noScaling.toString()) // 添加禁用自动扩展配置项，设置为true表示使用固定容量模式
            .put(DynamoAdmin.NO_BACKUP, noBackup.toString()) // 添加禁用备份配置项，设置为true表示不创建表备份
            .build(); // 构建不可变的options映射对象

    TableSchema tableSchema = mock(TableSchema.class); // 创建TableSchema的模拟对象，用于模拟表结构定义
    when(tableSchema.isTransactionTable()).thenReturn(true); // 设置模拟行为：当调用isTransactionTable方法时返回true，表示该表是事务表
    when(parser.parse()).thenReturn(Collections.singletonList(tableSchema)); // 设置模拟行为：当调用parser.parse()方法时返回包含tableSchema的列表，模拟schema解析结果

    Properties properties = new Properties(); // 创建Properties对象，用于存储数据库连接配置
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, region); // 设置接触点配置为region，表示AWS区域
    properties.setProperty(DatabaseConfig.USERNAME, user); // 设置用户名配置为aws_access_key，表示AWS访问密钥ID
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置密码配置为aws_secret_key，表示AWS秘密访问密钥
    properties.setProperty(DatabaseConfig.STORAGE, "dynamo"); // 设置存储类型配置为dynamo，表示使用DynamoDB作为存储后端
    properties.setProperty(DynamoConfig.ENDPOINT_OVERRIDE, endpointOverride); // 设置端点覆盖配置为endpoint，表示使用自定义的DynamoDB端点

    // Act // 测试执行阶段注释，表示接下来的代码执行被测试的操作
    commandLine.execute( // 执行命令行命令，传入各种参数来测试DynamoCommand的表创建功能
        "-u", // 传入用户名参数标志
        user, // 传入用户名值为aws_access_key
        "-p", // 传入密码参数标志
        password, // 传入密码值为aws_secret_key
        "--region", // 传入区域参数标志
        region, // 传入区域值为region
        "--endpoint-override", // 传入端点覆盖参数标志
        endpointOverride, // 传入端点覆盖值为endpoint
        "--no-scaling", // 传入禁用自动扩展参数标志
        "--no-backup", // 传入禁用备份参数标志
        "-r", // 传入请求单位参数标志
        ru, // 传入请求单位值为10
        "-f", // 传入schema文件参数标志
        schemaFile); // 传入schema文件路径为path_to_file

    // Assert // 测试断言阶段注释，表示接下来的代码用于验证执行结果是否符合预期
    verify(command).getSchemaParser(options); // 验证command对象的getSchemaParser方法是否被调用且传入了正确的options参数
    verify(parser).parse(); // 验证parser对象的parse方法是否被调用，确保schema被正确解析
    verify(command).getSchemaOperator(properties); // 验证command对象的getSchemaOperator方法是否被调用且传入了正确的properties参数
    verify(operator).createTables(anyList()); // 验证operator对象的createTables方法是否被调用，确保表被创建
    verify(operator).createCoordinatorTables(options); // 验证operator对象的createCoordinatorTables方法是否被调用，确保协调器表被创建（因为schema包含事务表）
  }

  @Test // 标记为JUnit5测试方法，测试使用正确参数创建非事务表时的命令执行
  public void // 方法声明开始，测试方法名称描述了测试场景：使用正确参数创建非事务表schema时应正确调用createTables方法
      call_WithProperArgumentsForCreatingTablesWithNonTransactionTableSchema_ShouldCallCreateTablesProperly() // 完整方法名，表示测试当使用正确参数创建不包含事务表的schema时，应该正确调用表的创建操作但不创建协调器表
          throws SchemaLoaderException { // 声明可能抛出SchemaLoaderException异常，表示schema加载过程中可能发生的错误
    // Arrange // 测试准备阶段注释，表示接下来的代码用于设置测试所需的数据和模拟对象
    Map<String, String> options = // 创建options映射，用于存储DynamoDB特定的表创建选项
        ImmutableMap.<String, String>builder() // 使用Google Guava构建器创建不可变Map，确保配置在测试过程中不会被修改
            .put(DynamoAdmin.REQUEST_UNIT, ru) // 添加请求单位配置项，设置DynamoDB表的读写容量为10个单位
            .put(DynamoAdmin.NO_SCALING, noScaling.toString()) // 添加禁用自动扩展配置项，设置为true表示使用固定容量模式
            .put(DynamoAdmin.NO_BACKUP, noBackup.toString()) // 添加禁用备份配置项，设置为true表示不创建表备份
            .build(); // 构建不可变的options映射对象

    TableSchema tableSchema = mock(TableSchema.class); // 创建TableSchema的模拟对象，用于模拟表结构定义
    when(tableSchema.isTransactionTable()).thenReturn(false); // 设置模拟行为：当调用isTransactionTable方法时返回false，表示该表不是事务表
    when(parser.parse()).thenReturn(Collections.singletonList(tableSchema)); // 设置模拟行为：当调用parser.parse()方法时返回包含tableSchema的列表，模拟schema解析结果

    Properties properties = new Properties(); // 创建Properties对象，用于存储数据库连接配置
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, region); // 设置接触点配置为region，表示AWS区域
    properties.setProperty(DatabaseConfig.USERNAME, user); // 设置用户名配置为aws_access_key，表示AWS访问密钥ID
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置密码配置为aws_secret_key，表示AWS秘密访问密钥
    properties.setProperty(DatabaseConfig.STORAGE, "dynamo"); // 设置存储类型配置为dynamo，表示使用DynamoDB作为存储后端
    properties.setProperty(DynamoConfig.ENDPOINT_OVERRIDE, endpointOverride); // 设置端点覆盖配置为endpoint，表示使用自定义的DynamoDB端点

    // Act // 测试执行阶段注释，表示接下来的代码执行被测试的操作
    commandLine.execute( // 执行命令行命令，传入各种参数来测试DynamoCommand的表创建功能
        "-u", // 传入用户名参数标志
        user, // 传入用户名值为aws_access_key
        "-p", // 传入密码参数标志
        password, // 传入密码值为aws_secret_key
        "--region", // 传入区域参数标志
        region, // 传入区域值为region
        "--endpoint-override", // 传入端点覆盖参数标志
        endpointOverride, // 传入端点覆盖值为endpoint
        "--no-scaling", // 传入禁用自动扩展参数标志
        "--no-backup", // 传入禁用备份参数标志
        "-r", // 传入请求单位参数标志
        ru, // 传入请求单位值为10
        "-f", // 传入schema文件参数标志
        schemaFile); // 传入schema文件路径为path_to_file

    // Assert // 测试断言阶段注释，表示接下来的代码用于验证执行结果是否符合预期
    verify(command).getSchemaParser(options); // 验证command对象的getSchemaParser方法是否被调用且传入了正确的options参数
    verify(parser).parse(); // 验证parser对象的parse方法是否被调用，确保schema被正确解析
    verify(command).getSchemaOperator(properties); // 验证command对象的getSchemaOperator方法是否被调用且传入了正确的properties参数
    verify(operator).createTables(anyList()); // 验证operator对象的createTables方法是否被调用，确保表被创建
    verify(operator, never()).createCoordinatorTables(options); // 验证operator对象的createCoordinatorTables方法从未被调用，确保不创建协调器表（因为schema不包含事务表）
  }

  @Test // 标记为JUnit5测试方法，测试使用正确参数删除事务表时的命令执行
  public void // 方法声明开始，测试方法名称描述了测试场景：使用正确参数删除事务表schema时应正确调用deleteTables方法
      call_WithProperArgumentsForDeletingTablesWithTransactionTableSchema_ShouldCallDeleteTablesProperly() // 完整方法名，表示测试当使用正确参数删除包含事务表的schema时，应该正确调用表的删除操作并删除协调器表
          throws SchemaLoaderException { // 声明可能抛出SchemaLoaderException异常，表示schema加载过程中可能发生的错误
    // Arrange // 测试准备阶段注释，表示接下来的代码用于设置测试所需的数据和模拟对象
    TableSchema tableSchema = mock(TableSchema.class); // 创建TableSchema的模拟对象，用于模拟表结构定义
    when(tableSchema.isTransactionTable()).thenReturn(true); // 设置模拟行为：当调用isTransactionTable方法时返回true，表示该表是事务表
    when(parser.parse()).thenReturn(Collections.singletonList(tableSchema)); // 设置模拟行为：当调用parser.parse()方法时返回包含tableSchema的列表，模拟schema解析结果

    Properties properties = new Properties(); // 创建Properties对象，用于存储数据库连接配置
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, region); // 设置接触点配置为region，表示AWS区域
    properties.setProperty(DatabaseConfig.USERNAME, user); // 设置用户名配置为aws_access_key，表示AWS访问密钥ID
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置密码配置为aws_secret_key，表示AWS秘密访问密钥
    properties.setProperty(DatabaseConfig.STORAGE, "dynamo"); // 设置存储类型配置为dynamo，表示使用DynamoDB作为存储后端
    properties.setProperty(DynamoConfig.ENDPOINT_OVERRIDE, endpointOverride); // 设置端点覆盖配置为endpoint，表示使用自定义的DynamoDB端点

    // Act // 测试执行阶段注释，表示接下来的代码执行被测试的操作
    commandLine.execute( // 执行命令行命令，传入各种参数来测试DynamoCommand的表删除功能
        "-u", // 传入用户名参数标志
        user, // 传入用户名值为aws_access_key
        "--region", // 传入区域参数标志
        region, // 传入区域值为region
        "--endpoint-override", // 传入端点覆盖参数标志
        endpointOverride, // 传入端点覆盖值为endpoint
        "-p", // 传入密码参数标志
        password, // 传入密码值为aws_secret_key
        "-f", // 传入schema文件参数标志
        schemaFile, // 传入schema文件路径为path_to_file
        "-D"); // 传入删除标志，表示执行删除操作

    // Assert // 测试断言阶段注释，表示接下来的代码用于验证执行结果是否符合预期
    verify(command).getSchemaParser(Collections.emptyMap()); // 验证command对象的getSchemaParser方法是否被调用且传入了空映射（删除操作不需要额外选项）
    verify(parser).parse(); // 验证parser对象的parse方法是否被调用，确保schema被正确解析
    verify(command).getSchemaOperator(properties); // 验证command对象的getSchemaOperator方法是否被调用且传入了正确的properties参数
    verify(operator).deleteTables(anyList()); // 验证operator对象的deleteTables方法是否被调用，确保表被删除
    verify(operator).dropCoordinatorTables(); // 验证operator对象的dropCoordinatorTables方法是否被调用，确保协调器表被删除（因为schema包含事务表）
  }

  @Test // 标记为JUnit5测试方法，测试使用正确参数删除非事务表时的命令执行
  public void // 方法声明开始，测试方法名称描述了测试场景：使用正确参数删除非事务表schema时应正确调用deleteTables方法
      call_WithProperArgumentsForDeletingTablesWithNonTransactionTableSchema_ShouldCallDeleteTablesProperly() // 完整方法名，表示测试当使用正确参数删除不包含事务表的schema时，应该正确调用表的删除操作但不删除协调器表
          throws SchemaLoaderException { // 声明可能抛出SchemaLoaderException异常，表示schema加载过程中可能发生的错误
    // Arrange // 测试准备阶段注释，表示接下来的代码用于设置测试所需的数据和模拟对象
    TableSchema tableSchema = mock(TableSchema.class); // 创建TableSchema的模拟对象，用于模拟表结构定义
    when(tableSchema.isTransactionTable()).thenReturn(false); // 设置模拟行为：当调用isTransactionTable方法时返回false，表示该表不是事务表
    when(parser.parse()).thenReturn(Collections.singletonList(tableSchema)); // 设置模拟行为：当调用parser.parse()方法时返回包含tableSchema的列表，模拟schema解析结果

    Properties properties = new Properties(); // 创建Properties对象，用于存储数据库连接配置
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, region); // 设置接触点配置为region，表示AWS区域
    properties.setProperty(DatabaseConfig.USERNAME, user); // 设置用户名配置为aws_access_key，表示AWS访问密钥ID
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置密码配置为aws_secret_key，表示AWS秘密访问密钥
    properties.setProperty(DatabaseConfig.STORAGE, "dynamo"); // 设置存储类型配置为dynamo，表示使用DynamoDB作为存储后端
    properties.setProperty(DynamoConfig.ENDPOINT_OVERRIDE, endpointOverride); // 设置端点覆盖配置为endpoint，表示使用自定义的DynamoDB端点

    // Act // 测试执行阶段注释，表示接下来的代码执行被测试的操作
    commandLine.execute( // 执行命令行命令，传入各种参数来测试DynamoCommand的表删除功能
        "-u", // 传入用户名参数标志
        user, // 传入用户名值为aws_access_key
        "--region", // 传入区域参数标志
        region, // 传入区域值为region
        "--endpoint-override", // 传入端点覆盖参数标志
        endpointOverride, // 传入端点覆盖值为endpoint
        "-p", // 传入密码参数标志
        password, // 传入密码值为aws_secret_key
        "-f", // 传入schema文件参数标志
        schemaFile, // 传入schema文件路径为path_to_file
        "-D"); // 传入删除标志，表示执行删除操作

    // Assert // 测试断言阶段注释，表示接下来的代码用于验证执行结果是否符合预期
    verify(command).getSchemaParser(Collections.emptyMap()); // 验证command对象的getSchemaParser方法是否被调用且传入了空映射（删除操作不需要额外选项）
    verify(parser).parse(); // 验证parser对象的parse方法是否被调用，确保schema被正确解析
    verify(command).getSchemaOperator(properties); // 验证command对象的getSchemaOperator方法是否被调用且传入了正确的properties参数
    verify(operator).deleteTables(anyList()); // 验证operator对象的deleteTables方法是否被调用，确保表被删除
    verify(operator, never()).dropCoordinatorTables(); // 验证operator对象的dropCoordinatorTables方法从未被调用，确保不删除协调器表（因为schema不包含事务表）
  }

  @Test // 标记为JUnit5测试方法，测试使用正确参数修复非事务表且带有no-backup选项时的命令执行
  public void // 方法声明开始，测试方法名称描述了测试场景：使用正确参数修复非事务表schema且带有no-backup选项时应正确调用repairTables方法
      call_ProperArgumentsForRepairingTablesGivenWithNonTransactionTableSchemaAndNoBackupOption_ShouldCallRepairTablesProperly() // 完整方法名，表示测试当使用正确参数修复不包含事务表的schema且带有no-backup选项时，应该正确调用表的修复操作
          throws SchemaLoaderException { // 声明可能抛出SchemaLoaderException异常，表示schema加载过程中可能发生的错误
    callProperArgumentsForRepairingTables(false, true); // 调用辅助方法，传入hasTransactionTables=false表示不包含事务表，hasBackupOption=true表示包含no-backup选项
  }

  @Test // 标记为JUnit5测试方法，测试使用正确参数修复非事务表时的命令执行
  public void // 方法声明开始，测试方法名称描述了测试场景：使用正确参数修复非事务表schema时应正确调用repairTables方法
      call_ProperArgumentsForRepairingTablesGivenWithNonTransactionTableSchema_ShouldCallRepairTablesProperly() // 完整方法名，表示测试当使用正确参数修复不包含事务表的schema时，应该正确调用表的修复操作
          throws SchemaLoaderException { // 声明可能抛出SchemaLoaderException异常，表示schema加载过程中可能发生的错误
    callProperArgumentsForRepairingTables(false, false); // 调用辅助方法，传入hasTransactionTables=false表示不包含事务表，hasBackupOption=false表示不包含no-backup选项
  }

  @Test // 标记为JUnit5测试方法，测试使用正确参数修复事务表时的命令执行
  public void // 方法声明开始，测试方法名称描述了测试场景：使用正确参数修复事务表schema时应正确调用repairTables方法
      call_ProperArgumentsForRepairingTablesGivenWithTransactionTableSchema_ShouldCallRepairTablesProperly() // 完整方法名，表示测试当使用正确参数修复包含事务表的schema时，应该正确调用表的修复操作
          throws SchemaLoaderException { // 声明可能抛出SchemaLoaderException异常，表示schema加载过程中可能发生的错误
    callProperArgumentsForRepairingTables(true, false); // 调用辅助方法，传入hasTransactionTables=true表示包含事务表，hasBackupOption=false表示不包含no-backup选项
  }

  @Test // 标记为JUnit5测试方法，测试使用正确参数修复事务表且带有no-backup选项时的命令执行
  public void // 方法声明开始，测试方法名称描述了测试场景：使用正确参数修复事务表schema且带有no-backup选项时应正确调用repairTables方法
      call_ProperArgumentsForRepairingTablesGivenWithTransactionTableSchemaAndNoBackupOption_ShouldCallRepairTablesProperly() // 完整方法名，表示测试当使用正确参数修复包含事务表的schema且带有no-backup选项时，应该正确调用表的修复操作
          throws SchemaLoaderException { // 声明可能抛出SchemaLoaderException异常，表示schema加载过程中可能发生的错误
    callProperArgumentsForRepairingTables(true, true); // 调用辅助方法，传入hasTransactionTables=true表示包含事务表，hasBackupOption=true表示包含no-backup选项
  }

  private void callProperArgumentsForRepairingTables( // 定义私有辅助方法，用于测试表修复功能，接受两个布尔参数控制测试场景
      boolean hasTransactionTables, boolean hasBackupOption) throws SchemaLoaderException { // 参数说明：hasTransactionTables表示是否包含事务表，hasBackupOption是否包含no-backup选项；声明可能抛出SchemaLoaderException异常
    // Arrange // 测试准备阶段注释，表示接下来的代码用于设置测试所需的数据和模拟对象
    Map<String, String> options = new HashMap<>(); // 创建options映射，用于存储DynamoDB特定的表修复选项
    if (hasBackupOption) { // 判断是否需要添加no-backup选项
      options.put(DynamoAdmin.NO_BACKUP, noBackup.toString()); // 添加禁用备份配置项到options，设置为true表示修复时不创建备份
    } // 结束if条件块

    TableSchema tableSchema = mock(TableSchema.class); // 创建TableSchema的模拟对象，用于模拟表结构定义
    if (hasTransactionTables) { // 判断是否为事务表
      when(tableSchema.isTransactionTable()).thenReturn(true); // 设置模拟行为：当调用isTransactionTable方法时返回true，表示该表是事务表
    } else { // 如果不是事务表
      when(tableSchema.isTransactionTable()).thenReturn(false); // 设置模拟行为：当调用isTransactionTable方法时返回false，表示该表不是事务表
    } // 结束if-else条件块
    when(parser.parse()).thenReturn(Collections.singletonList(tableSchema)); // 设置模拟行为：当调用parser.parse()方法时返回包含tableSchema的列表，模拟schema解析结果

    Properties properties = new Properties(); // 创建Properties对象，用于存储数据库连接配置
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, region); // 设置接触点配置为region，表示AWS区域
    properties.setProperty(DatabaseConfig.USERNAME, user); // 设置用户名配置为aws_access_key，表示AWS访问密钥ID
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置密码配置为aws_secret_key，表示AWS秘密访问密钥
    properties.setProperty(DatabaseConfig.STORAGE, "dynamo"); // 设置存储类型配置为dynamo，表示使用DynamoDB作为存储后端
    properties.setProperty(DynamoConfig.ENDPOINT_OVERRIDE, endpointOverride); // 设置端点覆盖配置为endpoint，表示使用自定义的DynamoDB端点

    List<String> args = // 创建命令行参数列表，用于存储要传递给命令的所有参数
        Lists.newArrayList( // 使用AssertJ的Lists工具类创建可变列表
            "-u", // 添加用户名参数标志
            user, // 添加用户名值为aws_access_key
            "--region", // 添加区域参数标志
            region, // 添加区域值为region
            "--endpoint-override", // 添加端点覆盖参数标志
            endpointOverride, // 添加端点覆盖值为endpoint
            "-p", // 添加密码参数标志
            password, // 添加密码值为aws_secret_key
            "-f", // 添加schema文件参数标志
            schemaFile, // 添加schema文件路径为path_to_file
            "--repair-all"); // 添加修复所有表标志，表示执行修复操作
    if (hasBackupOption) { // 判断是否需要添加no-backup选项
      args.add("--no-backup"); // 添加no-backup标志到参数列表
    } // 结束if条件块

    // Act // 测试执行阶段注释，表示接下来的代码执行被测试的操作
    commandLine.execute(args.toArray(new String[0])); // 执行命令行命令，将参数列表转换为字符串数组并传递给execute方法

    // Assert // 测试断言阶段注释，表示接下来的代码用于验证执行结果是否符合预期
    verify(command).getSchemaParser(options); // 验证command对象的getSchemaParser方法是否被调用且传入了正确的options参数
    verify(parser).parse(); // 验证parser对象的parse方法是否被调用，确保schema被正确解析
    verify(command).getSchemaOperator(properties); // 验证command对象的getSchemaOperator方法是否被调用且传入了正确的properties参数
    verify(operator).repairTables(anyList()); // 验证operator对象的repairTables方法是否被调用，确保表被修复
    if (hasTransactionTables) { // 判断是否包含事务表
      verify(operator).repairCoordinatorTables(options); // 验证operator对象的repairCoordinatorTables方法是否被调用，确保协调器表被修复
    } else { // 如果不包含事务表
      verify(operator, never()).repairCoordinatorTables(options); // 验证operator对象的repairCoordinatorTables方法从未被调用，确保不修复协调器表
    } // 结束if-else条件块
  }

  @Test // 标记为JUnit5测试方法，测试使用正确参数修改表时的命令执行
  public void call_WithProperArgumentsForAlteringTables_ShouldCallAlterTablesProperly() // 测试方法名称，表示测试当使用正确参数修改表时，应该正确调用表的修改操作
      throws SchemaLoaderException { // 声明可能抛出SchemaLoaderException异常，表示schema加载过程中可能发生的错误
    callWithProperArgumentForAlteringTables(false); // 调用辅助方法，传入hasNoScalingOptions=false表示不包含no-scaling选项
  }

  @Test // 标记为JUnit5测试方法，测试使用正确参数且带有no-scaling选项修改表时的命令执行
  public void // 方法声明开始，测试方法名称描述了测试场景：使用正确参数且带有no-scaling选项修改表时应正确调用alterTables方法
      call_WithProperArgumentsForAlteringTablesWithNoScalingOption_ShouldCallAlterTablesProperly() // 完整方法名，表示测试当使用正确参数修改表且带有no-scaling选项时，应该正确调用表的修改操作
          throws SchemaLoaderException { // 声明可能抛出SchemaLoaderException异常，表示schema加载过程中可能发生的错误
    callWithProperArgumentForAlteringTables(true); // 调用辅助方法，传入hasNoScalingOptions=true表示包含no-scaling选项
  }

  private void callWithProperArgumentForAlteringTables(boolean hasNoScalingOptions) // 定义私有辅助方法，用于测试表修改功能，接受布尔参数控制是否包含no-scaling选项
      throws SchemaLoaderException { // 声明可能抛出SchemaLoaderException异常，表示schema加载过程中可能发生的错误
    // Arrange // 测试准备阶段注释，表示接下来的代码用于设置测试所需的数据和模拟对象
    Map<String, String> options = new HashMap<>(); // 创建options映射，用于存储DynamoDB特定的表修改选项
    if (hasNoScalingOptions) { // 判断是否需要添加no-scaling选项
      options.put(DynamoAdmin.NO_SCALING, "true"); // 添加禁用自动扩展配置项到options，设置为true表示修改后的表使用固定容量模式
    } // 结束if条件块
    TableSchema tableSchema = mock(TableSchema.class); // 创建TableSchema的模拟对象，用于模拟表结构定义
    when(parser.parse()).thenReturn(Collections.singletonList(tableSchema)); // 设置模拟行为：当调用parser.parse()方法时返回包含tableSchema的列表，模拟schema解析结果

    Properties properties = new Properties(); // 创建Properties对象，用于存储数据库连接配置
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, region); // 设置接触点配置为region，表示AWS区域
    properties.setProperty(DatabaseConfig.USERNAME, user); // 设置用户名配置为aws_access_key，表示AWS访问密钥ID
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置密码配置为aws_secret_key，表示AWS秘密访问密钥
    properties.setProperty(DatabaseConfig.STORAGE, "dynamo"); // 设置存储类型配置为dynamo，表示使用DynamoDB作为存储后端
    properties.setProperty(DynamoConfig.ENDPOINT_OVERRIDE, endpointOverride); // 设置端点覆盖配置为endpoint，表示使用自定义的DynamoDB端点

    List<String> args = // 创建命令行参数列表，用于存储要传递给命令的所有参数
        Lists.newArrayList( // 使用AssertJ的Lists工具类创建可变列表
            "-u", // 添加用户名参数标志
            user, // 添加用户名值为aws_access_key
            "--region", // 添加区域参数标志
            region, // 添加区域值为region
            "--endpoint-override", // 添加端点覆盖参数标志
            endpointOverride, // 添加端点覆盖值为endpoint
            "-p", // 添加密码参数标志
            password, // 添加密码值为aws_secret_key
            "-f", // 添加schema文件参数标志
            schemaFile, // 添加schema文件路径为path_to_file
            "--alter"); // 添加修改表标志，表示执行修改操作
    if (hasNoScalingOptions) { // 判断是否需要添加no-scaling选项
      args.add("--no-scaling"); // 添加no-scaling标志到参数列表
    } // 结束if条件块

    // Act // 测试执行阶段注释，表示接下来的代码执行被测试的操作
    commandLine.execute(args.toArray(new String[0])); // 执行命令行命令，将参数列表转换为字符串数组并传递给execute方法

    // Assert // 测试断言阶段注释，表示接下来的代码用于验证执行结果是否符合预期
    verify(command).getSchemaParser(options); // 验证command对象的getSchemaParser方法是否被调用且传入了正确的options参数
    verify(parser).parse(); // 验证parser对象的parse方法是否被调用，确保schema被正确解析
    verify(command).getSchemaOperator(properties); // 验证command对象的getSchemaOperator方法是否被调用且传入了正确的properties参数
    verify(operator).alterTables(Collections.singletonList(tableSchema), options); // 验证operator对象的alterTables方法是否被调用且传入了正确的表schema和options参数，确保表被修改
  }

  @Test // 标记为JUnit5测试方法，测试缺少schema文件参数时的命令执行
  public void call_MissingSchemaFile_ShouldExitWithErrorCode() { // 测试方法名称，表示测试当缺少schema文件参数时，命令应该以错误码退出
    // Arrange // 测试准备阶段注释，表示接下来的代码用于设置测试所需的数据和模拟对象（此测试不需要准备数据）

    // Act // 测试执行阶段注释，表示接下来的代码执行被测试的操作
    int exitCode = commandLine.execute("-u", user, "-p", password, "--region", region); // 执行命令行命令，只传入基本认证参数但不传入schema文件，获取退出码

    // Assert // 测试断言阶段注释，表示接下来的代码用于验证执行结果是否符合预期
    Assertions.assertThat(exitCode).isEqualTo(ExitCode.USAGE); // 验证退出码等于USAGE，表示命令参数错误
    Assertions.assertThat(stringWriter.toString()) // 验证标准输出内容
        .contains("Missing required option: '--schema-file=<schemaFile>'"); // 确保输出包含缺少schema文件的错误提示信息
  }
} // 类定义结束