package com.scalar.db.schemaloader.command; // 包声明，定义该测试类所在的包路径

import static org.mockito.ArgumentMatchers.anyList; // 导入Mockito的静态方法，用于匹配任意List参数
import static org.mockito.Mockito.mock; // 导入Mockito的静态方法，用于创建Mock对象
import static org.mockito.Mockito.never; // 导入Mockito的静态方法，用于验证方法从未被调用
import static org.mockito.Mockito.verify; // 导入Mockito的静态方法，用于验证方法被调用
import static org.mockito.Mockito.when; // 导入Mockito的静态方法，用于设置Mock对象的行为

import com.google.common.collect.ImmutableMap; // 导入Google Guava的不可变Map类，用于创建不可变映射
import com.scalar.db.config.DatabaseConfig; // 导入ScalarDB数据库配置类，用于管理数据库连接配置
import com.scalar.db.schemaloader.SchemaLoaderException; // 导入SchemaLoader异常类，用于处理Schema加载过程中的异常
import com.scalar.db.schemaloader.TableSchema; // 导入TableSchema类，表示表的Schema定义
import com.scalar.db.storage.cosmos.CosmosAdmin; // 导入CosmosAdmin类，用于Cosmos DB的管理操作
import java.util.Collections; // 导入Java集合工具类，用于创建不可修改的集合
import java.util.Map; // 导入Java Map接口，用于键值对映射
import java.util.Properties; // 导入Java Properties类，用于配置属性管理
import org.assertj.core.api.Assertions; // 导入AssertJ断言库，用于编写更易读的断言
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，用于标记测试方法
import picocli.CommandLine.ExitCode; // 导入picocli命令行框架的退出码枚举，用于表示命令执行结果

public class CosmosCommandTest extends StorageSpecificCommandTestBase { // CosmosCommand测试类，继承自存储特定命令测试基类，用于测试Cosmos DB相关的命令行操作

  private static final String host = "cosmos_uri"; // 定义Cosmos DB的URI地址常量，用于测试连接
  private static final String password = "cosmos_key"; // 定义Cosmos DB的密钥常量，用于测试认证
  private static final String ru = "10"; // 定义请求单位常量，表示Cosmos DB的吞吐量配置
  private static final Boolean noScaling = true; // 定义是否禁用自动缩放的标志常量，true表示禁用
  private static final String schemaFile = "path_to_file"; // 定义Schema文件路径常量，用于测试Schema加载

  @Override // 重写父类方法，提供特定于Cosmos DB的命令实例
  protected StorageSpecificCommand getCommand() { // 获取CosmosCommand实例的方法，用于创建测试所需的命令对象
    return new CosmosCommand(); // 返回一个新的CosmosCommand对象
  }

  @Test // 测试方法注解，标记以下方法为JUnit测试用例
  public void // 测试方法的可见性修饰符和返回类型
      call_WithProperArgumentsForCreatingTablesWithTransactionTableSchema_ShouldCallCreateTablesProperly() // 测试方法名称，描述测试场景：使用正确参数创建包含事务表的Schema时应正确调用创建表方法
          throws SchemaLoaderException { // 方法声明可能抛出的异常类型
    // Arrange // 测试准备阶段，设置测试所需的数据和Mock对象
    Map<String, String> options = // 创建选项Map，用于存储Cosmos DB特定的配置选项
        ImmutableMap.<String, String>builder() // 使用ImmutableMap构建器创建不可变Map
            .put(CosmosAdmin.REQUEST_UNIT, ru) // 添加请求单位配置项，值为ru常量
            .put(CosmosAdmin.NO_SCALING, noScaling.toString()) // 添加禁用缩放配置项，将布尔值转换为字符串
            .build(); // 构建不可变Map

    TableSchema tableSchema = mock(TableSchema.class); // 创建TableSchema的Mock对象，用于模拟表Schema
    when(tableSchema.isTransactionTable()).thenReturn(true); // 设置Mock对象行为：当调用isTransactionTable方法时返回true，表示这是一个事务表
    when(parser.parse()).thenReturn(Collections.singletonList(tableSchema)); // 设置parser Mock对象行为：当调用parse方法时返回包含tableSchema的列表

    Properties properties = new Properties(); // 创建Properties对象，用于存储数据库连接配置
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, host); // 设置连接点属性，值为host常量
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置密码属性，值为password常量
    properties.setProperty(DatabaseConfig.STORAGE, "cosmos"); // 设置存储类型属性，指定为cosmos

    // Act // 测试执行阶段，调用被测试的方法
    commandLine.execute("-h", host, "-p", password, "--no-scaling", "-r", ru, "-f", schemaFile); // 执行命令行命令，传入主机、密码、禁用缩放、请求单位和Schema文件参数

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(command).getSchemaParser(options); // 验证command对象的getSchemaParser方法是否被调用，且参数为options
    verify(parser).parse(); // 验证parser对象的parse方法是否被调用
    verify(command).getSchemaOperator(properties); // 验证command对象的getSchemaOperator方法是否被调用，且参数为properties
    verify(operator).createTables(anyList()); // 验证operator对象的createTables方法是否被调用，参数为任意List
    verify(operator).createCoordinatorTables(options); // 验证operator对象的createCoordinatorTables方法是否被调用，因为Schema包含事务表
  }

  @Test // 测试方法注解，标记以下方法为JUnit测试用例
  public void // 测试方法的可见性修饰符和返回类型
      call_WithProperArgumentsForCreatingTablesWithNonTransactionTableSchema_ShouldCallCreateTablesProperly() // 测试方法名称，描述测试场景：使用正确参数创建不包含事务表的Schema时应正确调用创建表方法
          throws SchemaLoaderException { // 方法声明可能抛出的异常类型
    // Arrange // 测试准备阶段，设置测试所需的数据和Mock对象
    Map<String, String> options = // 创建选项Map，用于存储Cosmos DB特定的配置选项
        ImmutableMap.<String, String>builder() // 使用ImmutableMap构建器创建不可变Map
            .put(CosmosAdmin.REQUEST_UNIT, ru) // 添加请求单位配置项，值为ru常量
            .put(CosmosAdmin.NO_SCALING, noScaling.toString()) // 添加禁用缩放配置项，将布尔值转换为字符串
            .build(); // 构建不可变Map

    TableSchema tableSchema = mock(TableSchema.class); // 创建TableSchema的Mock对象，用于模拟表Schema
    when(tableSchema.isTransactionTable()).thenReturn(false); // 设置Mock对象行为：当调用isTransactionTable方法时返回false，表示这不是一个事务表
    when(parser.parse()).thenReturn(Collections.singletonList(tableSchema)); // 设置parser Mock对象行为：当调用parse方法时返回包含tableSchema的列表

    Properties properties = new Properties(); // 创建Properties对象，用于存储数据库连接配置
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, host); // 设置连接点属性，值为host常量
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置密码属性，值为password常量
    properties.setProperty(DatabaseConfig.STORAGE, "cosmos"); // 设置存储类型属性，指定为cosmos

    // Act // 测试执行阶段，调用被测试的方法
    commandLine.execute("-h", host, "-p", password, "--no-scaling", "-r", ru, "-f", schemaFile); // 执行命令行命令，传入主机、密码、禁用缩放、请求单位和Schema文件参数

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(command).getSchemaParser(options); // 验证command对象的getSchemaParser方法是否被调用，且参数为options
    verify(parser).parse(); // 验证parser对象的parse方法是否被调用
    verify(command).getSchemaOperator(properties); // 验证command对象的getSchemaOperator方法是否被调用，且参数为properties
    verify(operator).createTables(anyList()); // 验证operator对象的createTables方法是否被调用，参数为任意List
    verify(operator, never()).createCoordinatorTables(options); // 验证operator对象的createCoordinatorTables方法从未被调用，因为Schema不包含事务表
  }

  @Test // 测试方法注解，标记以下方法为JUnit测试用例
  public void // 测试方法的可见性修饰符和返回类型
      call_WithProperArgumentsForDeletingTablesWithTransactionTableSchema_ShouldCallDeleteTablesProperly() // 测试方法名称，描述测试场景：使用正确参数删除包含事务表的Schema时应正确调用删除表方法
          throws SchemaLoaderException { // 方法声明可能抛出的异常类型
    // Arrange // 测试准备阶段，设置测试所需的数据和Mock对象
    TableSchema tableSchema = mock(TableSchema.class); // 创建TableSchema的Mock对象，用于模拟表Schema
    when(tableSchema.isTransactionTable()).thenReturn(true); // 设置Mock对象行为：当调用isTransactionTable方法时返回true，表示这是一个事务表
    when(parser.parse()).thenReturn(Collections.singletonList(tableSchema)); // 设置parser Mock对象行为：当调用parse方法时返回包含tableSchema的列表

    Properties properties = new Properties(); // 创建Properties对象，用于存储数据库连接配置
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, host); // 设置连接点属性，值为host常量
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置密码属性，值为password常量
    properties.setProperty(DatabaseConfig.STORAGE, "cosmos"); // 设置存储类型属性，指定为cosmos

    // Act // 测试执行阶段，调用被测试的方法
    commandLine.execute("-h", host, "-p", password, "-f", schemaFile, "-D"); // 执行命令行命令，传入主机、密码、Schema文件和删除标志参数

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(command).getSchemaParser(Collections.emptyMap()); // 验证command对象的getSchemaParser方法是否被调用，参数为空Map
    verify(parser).parse(); // 验证parser对象的parse方法是否被调用
    verify(command).getSchemaOperator(properties); // 验证command对象的getSchemaOperator方法是否被调用，且参数为properties
    verify(operator).deleteTables(anyList()); // 验证operator对象的deleteTables方法是否被调用，参数为任意List
    verify(operator).dropCoordinatorTables(); // 验证operator对象的dropCoordinatorTables方法是否被调用，因为Schema包含事务表
  }

  @Test // 测试方法注解，标记以下方法为JUnit测试用例
  public void // 测试方法的可见性修饰符和返回类型
      call_WithProperArgumentsForDeletingTablesWithNonTransactionTableSchema_ShouldCallDeleteTablesProperly() // 测试方法名称，描述测试场景：使用正确参数删除不包含事务表的Schema时应正确调用删除表方法
          throws SchemaLoaderException { // 方法声明可能抛出的异常类型
    // Arrange // 测试准备阶段，设置测试所需的数据和Mock对象
    TableSchema tableSchema = mock(TableSchema.class); // 创建TableSchema的Mock对象，用于模拟表Schema
    when(tableSchema.isTransactionTable()).thenReturn(false); // 设置Mock对象行为：当调用isTransactionTable方法时返回false，表示这不是一个事务表
    when(parser.parse()).thenReturn(Collections.singletonList(tableSchema)); // 设置parser Mock对象行为：当调用parse方法时返回包含tableSchema的列表

    Properties properties = new Properties(); // 创建Properties对象，用于存储数据库连接配置
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, host); // 设置连接点属性，值为host常量
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置密码属性，值为password常量
    properties.setProperty(DatabaseConfig.STORAGE, "cosmos"); // 设置存储类型属性，指定为cosmos

    // Act // 测试执行阶段，调用被测试的方法
    commandLine.execute("-h", host, "-p", password, "-f", schemaFile, "-D"); // 执行命令行命令，传入主机、密码、Schema文件和删除标志参数

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(command).getSchemaParser(Collections.emptyMap()); // 验证command对象的getSchemaParser方法是否被调用，参数为空Map
    verify(parser).parse(); // 验证parser对象的parse方法是否被调用
    verify(command).getSchemaOperator(properties); // 验证command对象的getSchemaOperator方法是否被调用，且参数为properties
    verify(operator).deleteTables(anyList()); // 验证operator对象的deleteTables方法是否被调用，参数为任意List
    verify(operator, never()).dropCoordinatorTables(); // 验证operator对象的dropCoordinatorTables方法从未被调用，因为Schema不包含事务表
  }

  @Test // 测试方法注解，标记以下方法为JUnit测试用例
  public void // 测试方法的可见性修饰符和返回类型
      call_ProperArgumentsForRepairingTablesGivenWithNonTransactionTableSchema_ShouldCallRepairTablesProperly() // 测试方法名称，描述测试场景：使用正确参数修复不包含事务表的Schema时应正确调用修复表方法
          throws SchemaLoaderException { // 方法声明可能抛出的异常类型
    callProperArgumentsForRepairingTables(false); // 调用辅助方法，传入false表示不包含事务表
  }

  @Test // 测试方法注解，标记以下方法为JUnit测试用例
  public void // 测试方法的可见性修饰符和返回类型
      call_ProperArgumentsForRepairingTablesGivenWithTransactionTableSchema_ShouldCallRepairTablesProperly() // 测试方法名称，描述测试场景：使用正确参数修复包含事务表的Schema时应正确调用修复表方法
          throws SchemaLoaderException { // 方法声明可能抛出的异常类型
    callProperArgumentsForRepairingTables(true); // 调用辅助方法，传入true表示包含事务表
  }

  private void callProperArgumentsForRepairingTables(boolean hasTransactionTables) // 私有辅助方法，用于测试修复表功能，参数表示是否包含事务表
      throws SchemaLoaderException { // 方法声明可能抛出的异常类型
    // Arrange // 测试准备阶段，设置测试所需的数据和Mock对象
    Map<String, String> options = ImmutableMap.of(); // 创建空的不可变Map，用于存储Cosmos DB特定的配置选项

    TableSchema tableSchema = mock(TableSchema.class); // 创建TableSchema的Mock对象，用于模拟表Schema
    if (hasTransactionTables) { // 判断是否包含事务表
      when(tableSchema.isTransactionTable()).thenReturn(true); // 如果包含事务表，设置Mock对象行为返回true
    } else { // 如果不包含事务表
      when(tableSchema.isTransactionTable()).thenReturn(false); // 设置Mock对象行为返回false
    }
    when(parser.parse()).thenReturn(Collections.singletonList(tableSchema)); // 设置parser Mock对象行为：当调用parse方法时返回包含tableSchema的列表

    Properties properties = new Properties(); // 创建Properties对象，用于存储数据库连接配置
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, host); // 设置连接点属性，值为host常量
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置密码属性，值为password常量
    properties.setProperty(DatabaseConfig.STORAGE, "cosmos"); // 设置存储类型属性，指定为cosmos

    // Act // 测试执行阶段，调用被测试的方法
    commandLine.execute("-h", host, "-p", password, "-f", schemaFile, "--repair-all"); // 执行命令行命令，传入主机、密码、Schema文件和修复所有标志参数

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(command).getSchemaParser(options); // 验证command对象的getSchemaParser方法是否被调用，且参数为options
    verify(parser).parse(); // 验证parser对象的parse方法是否被调用
    verify(command).getSchemaOperator(properties); // 验证command对象的getSchemaOperator方法是否被调用，且参数为properties
    verify(operator).repairTables(anyList()); // 验证operator对象的repairTables方法是否被调用，参数为任意List
    if (hasTransactionTables) { // 判断是否包含事务表
      verify(operator).repairCoordinatorTables(options); // 如果包含事务表，验证repairCoordinatorTables方法是否被调用
    } else { // 如果不包含事务表
      verify(operator, never()).repairCoordinatorTables(options); // 验证repairCoordinatorTables方法从未被调用
    }
  }

  @Test // 测试方法注解，标记以下方法为JUnit测试用例
  public void call_ProperArgumentsForAlteringTables_ShouldAlterTablesProperly() // 测试方法名称，描述测试场景：使用正确参数修改表时应正确调用修改表方法
      throws SchemaLoaderException { // 方法声明可能抛出的异常类型
    // Arrange // 测试准备阶段，设置测试所需的数据和Mock对象
    Map<String, String> options = ImmutableMap.of(); // 创建空的不可变Map，用于存储Cosmos DB特定的配置选项

    TableSchema tableSchema = mock(TableSchema.class); // 创建TableSchema的Mock对象，用于模拟表Schema
    when(parser.parse()).thenReturn(Collections.singletonList(tableSchema)); // 设置parser Mock对象行为：当调用parse方法时返回包含tableSchema的列表

    Properties properties = new Properties(); // 创建Properties对象，用于存储数据库连接配置
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, host); // 设置连接点属性，值为host常量
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置密码属性，值为password常量
    properties.setProperty(DatabaseConfig.STORAGE, "cosmos"); // 设置存储类型属性，指定为cosmos

    // Act // 测试执行阶段，调用被测试的方法
    commandLine.execute("-h", host, "-p", password, "-f", schemaFile, "--alter"); // 执行命令行命令，传入主机、密码、Schema文件和修改标志参数

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(command).getSchemaParser(options); // 验证command对象的getSchemaParser方法是否被调用，且参数为options
    verify(parser).parse(); // 验证parser对象的parse方法是否被调用
    verify(command).getSchemaOperator(properties); // 验证command对象的getSchemaOperator方法是否被调用，且参数为properties
    verify(operator).alterTables(Collections.singletonList(tableSchema), options); // 验证operator对象的alterTables方法是否被调用，参数为tableSchema列表和options
  }

  @Test // 测试方法注解，标记以下方法为JUnit测试用例
  public void call_MissingSchemaFile_ShouldExitWithErrorCode() { // 测试方法名称，描述测试场景：缺少Schema文件时应以错误码退出
    // Arrange // 测试准备阶段，设置测试所需的数据和Mock对象

    // Act // 测试执行阶段，调用被测试的方法
    int exitCode = commandLine.execute("-h", host, "-p", password); // 执行命令行命令，只传入主机和密码参数，不传入Schema文件

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    Assertions.assertThat(exitCode).isEqualTo(ExitCode.USAGE); // 验证退出码是否为USAGE，表示参数使用错误
    Assertions.assertThat(stringWriter.toString()) // 验证输出字符串
        .contains("Missing required option: '--schema-file=<schemaFile>'"); // 验证输出中是否包含缺少Schema文件的错误信息
  }
}