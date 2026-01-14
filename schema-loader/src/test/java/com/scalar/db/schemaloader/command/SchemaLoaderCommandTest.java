package com.scalar.db.schemaloader.command;

import static org.mockito.Mockito.mockStatic;

import com.google.common.collect.ImmutableMap;
import com.scalar.db.schemaloader.SchemaLoader;
import com.scalar.db.storage.cassandra.CassandraAdmin;
import com.scalar.db.storage.dynamo.DynamoAdmin;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.Map;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.MockitoAnnotations;
import picocli.CommandLine;
import picocli.CommandLine.ExitCode;

public class SchemaLoaderCommandTest { // SchemaLoaderCommand的单元测试类，用于测试命令行参数解析和SchemaLoader静态方法的调用

  private static final String replicationStrategy = "SimpleStrategy"; // Cassandra复制策略常量，用于测试参数传递
  private static final String compactionStrategy = "LCS"; // Cassandra压缩策略常量，用于测试参数传递
  private static final String replicationFactor = "1"; // Cassandra复制因子常量，用于测试参数传递
  private static final String ru = "10"; // DynamoDB请求单位常量，用于测试参数传递
  private static final Boolean noScaling = true; // DynamoDB是否禁用自动扩容的常量，用于测试参数传递
  private static final Boolean noBackup = true; // DynamoDB是否禁用备份的常量，用于测试参数传递
  private static final String schemaFile = "path_to_file"; // schema文件路径常量，用于测试参数传递
  private static final String configFile = "path_to_config_file"; // 配置文件路径常量，用于测试参数传递

  private AutoCloseable closeable; // Mockito注解处理器自动关闭对象，用于在测试后清理Mockito资源
  private MockedStatic<SchemaLoader> schemaLoaderMockedStatic; // SchemaLoader静态方法的Mock对象，用于验证静态方法调用

  private CommandLine commandLine; // Picocli命令行对象，用于执行命令行参数解析和执行
  private StringWriter stringWriter; // 字符串写入器，用于捕获命令行输出以便断言验证

  @BeforeEach
  public void setUp() { // 每个测试方法执行前的初始化方法，设置测试环境
    closeable = MockitoAnnotations.openMocks(this); // 初始化Mockito注解处理器，启用@Mock等注解
    schemaLoaderMockedStatic = mockStatic(SchemaLoader.class); // 创建SchemaLoader静态方法的Mock对象，用于验证方法调用
    commandLine = new CommandLine(new SchemaLoaderCommand()); // 创建Picocli命令行对象，包装SchemaLoaderCommand实例

    stringWriter = new StringWriter(); // 创建字符串写入器，用于捕获输出
    PrintWriter printWriter = new PrintWriter(stringWriter); // 创建打印写入器，包装字符串写入器
    commandLine.setOut(printWriter); // 设置命令行标准输出到打印写入器
    commandLine.setErr(printWriter); // 设置命令行错误输出到打印写入器
  }

  @AfterEach
  public void tearDown() throws Exception { // 每个测试方法执行后的清理方法，释放测试资源
    schemaLoaderMockedStatic.close(); // 关闭SchemaLoader静态Mock对象，释放Mock资源
    closeable.close(); // 关闭Mockito自动关闭对象，清理Mockito资源
  }

  @Test
  public void call_WithProperArgumentsForCreatingTables_ShouldCallLoadProperly() { // 测试方法：验证使用正确参数创建表时，正确调用SchemaLoader.load方法
    // Arrange
    Map<String, String> options = // 构建选项映射，包含Cassandra和DynamoDB的各种配置参数
        ImmutableMap.<String, String>builder() // 创建不可变Map的构建器
            .put(CassandraAdmin.REPLICATION_STRATEGY, replicationStrategy) // 添加Cassandra复制策略选项
            .put(CassandraAdmin.COMPACTION_STRATEGY, compactionStrategy) // 添加Cassandra压缩策略选项
            .put(CassandraAdmin.REPLICATION_FACTOR, replicationFactor) // 添加Cassandra复制因子选项
            .put(DynamoAdmin.REQUEST_UNIT, ru) // 添加DynamoDB请求单位选项
            .put(DynamoAdmin.NO_SCALING, noScaling.toString()) // 添加DynamoDB禁用自动扩容选项
            .put(DynamoAdmin.NO_BACKUP, noBackup.toString()) // 添加DynamoDB禁用备份选项
            .build(); // 构建不可变Map

    // Act
    commandLine.execute( // 执行命令行，传入创建表所需的各种参数
        "--config", // 指定配置文件路径参数名
        configFile, // 配置文件路径值
        "--replication-strategy", // 指定复制策略参数名
        replicationStrategy, // 复制策略值
        "--compaction-strategy", // 指定压缩策略参数名
        compactionStrategy, // 压缩策略值
        "--replication-factor", // 指定复制因子参数名
        replicationFactor, // 复制因子值
        "--ru", // 指定请求单位参数名
        ru, // 请求单位值
        "--no-scaling", // 指定禁用自动扩容标志
        "--no-backup", // 指定禁用备份标志
        "-f", // 指定schema文件路径参数名（短选项）
        schemaFile, // schema文件路径值
        "--coordinator", // 指定创建coordinator表标志
        "--replication-tables"); // 指定创建replication表标志

    // Assert
    schemaLoaderMockedStatic.verify( // 验证SchemaLoader.load静态方法是否被正确调用
        () -> SchemaLoader.load(Paths.get(configFile), Paths.get(schemaFile), options, true, true)); // 验证调用参数：配置文件路径、schema文件路径、选项、coordinator标志、replication表标志
  }

  @Test
  public void
      call_WithProperArgumentsForCreatingTablesWithoutCoordinatorArgument_ShouldCallLoadProperly() { // 测试方法：验证不指定coordinator参数时创建表，正确调用SchemaLoader.load方法且coordinator参数为false
    // Arrange
    Map<String, String> options = // 构建选项映射，包含Cassandra和DynamoDB的各种配置参数
        ImmutableMap.<String, String>builder() // 创建不可变Map的构建器
            .put(CassandraAdmin.REPLICATION_STRATEGY, replicationStrategy) // 添加Cassandra复制策略选项
            .put(CassandraAdmin.COMPACTION_STRATEGY, compactionStrategy) // 添加Cassandra压缩策略选项
            .put(CassandraAdmin.REPLICATION_FACTOR, replicationFactor) // 添加Cassandra复制因子选项
            .put(DynamoAdmin.REQUEST_UNIT, ru) // 添加DynamoDB请求单位选项
            .put(DynamoAdmin.NO_SCALING, noScaling.toString()) // 添加DynamoDB禁用自动扩容选项
            .put(DynamoAdmin.NO_BACKUP, noBackup.toString()) // 添加DynamoDB禁用备份选项
            .build(); // 构建不可变Map

    // Act
    commandLine.execute( // 执行命令行，传入创建表所需的各种参数（不包含--coordinator）
        "--config", // 指定配置文件路径参数名
        configFile, // 配置文件路径值
        "--replication-strategy", // 指定复制策略参数名
        replicationStrategy, // 复制策略值
        "--compaction-strategy", // 指定压缩策略参数名
        compactionStrategy, // 压缩策略值
        "--replication-factor", // 指定复制因子参数名
        replicationFactor, // 复制因子值
        "--ru", // 指定请求单位参数名
        ru, // 请求单位值
        "--no-scaling", // 指定禁用自动扩容标志
        "--no-backup", // 指定禁用备份标志
        "-f", // 指定schema文件路径参数名（短选项）
        schemaFile, // schema文件路径值
        "--replication-tables"); // 指定创建replication表标志

    // Assert
    schemaLoaderMockedStatic.verify( // 验证SchemaLoader.load静态方法是否被正确调用
        () -> // 验证lambda表达式中的方法调用
            SchemaLoader.load(Paths.get(configFile), Paths.get(schemaFile), options, false, true)); // 验证调用参数：配置文件路径、schema文件路径、选项、coordinator标志为false、replication表标志为true
  }

  @Test
  public void
      call_WithProperArgumentsForCreatingTablesWithoutReplicationTablesArgument_ShouldCallLoadProperly() { // 测试方法：验证不指定replication-tables参数时创建表，正确调用SchemaLoader.load方法且replicationTables参数为false
    // Arrange
    Map<String, String> options = // 构建选项映射，包含Cassandra和DynamoDB的各种配置参数
        ImmutableMap.<String, String>builder() // 创建不可变Map的构建器
            .put(CassandraAdmin.REPLICATION_STRATEGY, replicationStrategy) // 添加Cassandra复制策略选项
            .put(CassandraAdmin.COMPACTION_STRATEGY, compactionStrategy) // 添加Cassandra压缩策略选项
            .put(CassandraAdmin.REPLICATION_FACTOR, replicationFactor) // 添加Cassandra复制因子选项
            .put(DynamoAdmin.REQUEST_UNIT, ru) // 添加DynamoDB请求单位选项
            .put(DynamoAdmin.NO_SCALING, noScaling.toString()) // 添加DynamoDB禁用自动扩容选项
            .put(DynamoAdmin.NO_BACKUP, noBackup.toString()) // 添加DynamoDB禁用备份选项
            .build(); // 构建不可变Map

    // Act
    commandLine.execute( // 执行命令行，传入创建表所需的各种参数（不包含--replication-tables）
        "--config", // 指定配置文件路径参数名
        configFile, // 配置文件路径值
        "--replication-strategy", // 指定复制策略参数名
        replicationStrategy, // 复制策略值
        "--compaction-strategy", // 指定压缩策略参数名
        compactionStrategy, // 压缩策略值
        "--replication-factor", // 指定复制因子参数名
        replicationFactor, // 复制因子值
        "--ru", // 指定请求单位参数名
        ru, // 请求单位值
        "--no-scaling", // 指定禁用自动扩容标志
        "--no-backup", // 指定禁用备份标志
        "-f", // 指定schema文件路径参数名（短选项）
        schemaFile, // schema文件路径值
        "--coordinator"); // 指定创建coordinator表标志

    // Assert
    schemaLoaderMockedStatic.verify( // 验证SchemaLoader.load静态方法是否被正确调用
        () -> // 验证lambda表达式中的方法调用
            SchemaLoader.load(Paths.get(configFile), Paths.get(schemaFile), options, true, false)); // 验证调用参数：配置文件路径、schema文件路径、选项、coordinator标志为true、replication表标志为false
  }

  @Test
  public void
      call_WithProperArgumentsForCreatingTablesWithoutSchemaFileArgument_ShouldCallLoadProperly() { // 测试方法：验证不指定schema文件参数时创建表，正确调用SchemaLoader.load方法且schemaFile参数为null
    // Arrange
    Map<String, String> options = // 构建选项映射，包含Cassandra和DynamoDB的各种配置参数
        ImmutableMap.<String, String>builder() // 创建不可变Map的构建器
            .put(CassandraAdmin.REPLICATION_STRATEGY, replicationStrategy) // 添加Cassandra复制策略选项
            .put(CassandraAdmin.COMPACTION_STRATEGY, compactionStrategy) // 添加Cassandra压缩策略选项
            .put(CassandraAdmin.REPLICATION_FACTOR, replicationFactor) // 添加Cassandra复制因子选项
            .put(DynamoAdmin.REQUEST_UNIT, ru) // 添加DynamoDB请求单位选项
            .put(DynamoAdmin.NO_SCALING, noScaling.toString()) // 添加DynamoDB禁用自动扩容选项
            .put(DynamoAdmin.NO_BACKUP, noBackup.toString()) // 添加DynamoDB禁用备份选项
            .build(); // 构建不可变Map

    // Act
    commandLine.execute( // 执行命令行，传入创建表所需的各种参数（不包含schema文件路径）
        "--config", // 指定配置文件路径参数名
        configFile, // 配置文件路径值
        "--replication-strategy", // 指定复制策略参数名
        replicationStrategy, // 复制策略值
        "--compaction-strategy", // 指定压缩策略参数名
        compactionStrategy, // 压缩策略值
        "--replication-factor", // 指定复制因子参数名
        replicationFactor, // 复制因子值
        "--ru", // 指定请求单位参数名
        ru, // 请求单位值
        "--no-scaling", // 指定禁用自动扩容标志
        "--no-backup", // 指定禁用备份标志
        "--coordinator"); // 指定创建coordinator表标志

    // Assert
    schemaLoaderMockedStatic.verify( // 验证SchemaLoader.load静态方法是否被正确调用
        () -> SchemaLoader.load(Paths.get(configFile), (Path) null, options, true, false)); // 验证调用参数：配置文件路径、schema文件路径为null、选项、coordinator标志为true、replication表标志为false
  }

  @Test
  public void call_WithProperArgumentsForDeletingTables_ShouldCallUnloadProperly() { // 测试方法：验证使用正确参数删除表时，正确调用SchemaLoader.unload方法
    // Arrange
    String schemaFile = "path_to_file"; // 定义schema文件路径变量
    String configFile = "path_to_config_file"; // 定义配置文件路径变量

    // Act
    commandLine.execute( // 执行命令行，传入删除表所需的各种参数
        "-f", schemaFile, // 指定schema文件路径（短选项）
        "-D", // 指定删除操作标志
        "--config", configFile, // 指定配置文件路径
        "--coordinator", // 指定删除coordinator表标志
        "--replication-tables"); // 指定删除replication表标志

    // Assert
    schemaLoaderMockedStatic.verify( // 验证SchemaLoader.unload静态方法是否被正确调用
        () -> SchemaLoader.unload(Paths.get(configFile), Paths.get(schemaFile), true, true)); // 验证调用参数：配置文件路径、schema文件路径、coordinator标志为true、replication表标志为true
  }

  @Test
  public void
      call_WithProperArgumentsForDeletingTablesWithoutCoordinatorArgument_ShouldCallUnloadProperly() { // 测试方法：验证不指定coordinator参数时删除表，正确调用SchemaLoader.unload方法且coordinator参数为false
    // Arrange
    String schemaFile = "path_to_file"; // 定义schema文件路径变量
    String configFile = "path_to_config_file"; // 定义配置文件路径变量

    // Act
    commandLine.execute( // 执行命令行，传入删除表所需的各种参数（不包含--coordinator）
        "-f", schemaFile, // 指定schema文件路径（短选项）
        "-D", // 指定删除操作标志
        "--config", configFile, // 指定配置文件路径
        "--replication-tables"); // 指定删除replication表标志

    // Assert
    schemaLoaderMockedStatic.verify( // 验证SchemaLoader.unload静态方法是否被正确调用
        () -> SchemaLoader.unload(Paths.get(configFile), Paths.get(schemaFile), false, true)); // 验证调用参数：配置文件路径、schema文件路径、coordinator标志为false、replication表标志为true
  }

  @Test
  public void
      call_WithProperArgumentsForDeletingTablesWithoutReplicationTablesArgument_ShouldCallUnloadProperly() { // 测试方法：验证不指定replication-tables参数时删除表，正确调用SchemaLoader.unload方法且replicationTables参数为false
    // Arrange
    String schemaFile = "path_to_file"; // 定义schema文件路径变量
    String configFile = "path_to_config_file"; // 定义配置文件路径变量

    // Act
    commandLine.execute( // 执行命令行，传入删除表所需的各种参数（不包含--replication-tables）
        "-f", schemaFile, // 指定schema文件路径（短选项）
        "-D", // 指定删除操作标志
        "--config", configFile, // 指定配置文件路径
        "--coordinator"); // 指定删除coordinator表标志

    // Assert
    schemaLoaderMockedStatic.verify( // 验证SchemaLoader.unload静态方法是否被正确调用
        () -> SchemaLoader.unload(Paths.get(configFile), Paths.get(schemaFile), true, false)); // 验证调用参数：配置文件路径、schema文件路径、coordinator标志为true、replication表标志为false
  }

  @Test
  public void
      call_WithProperArgumentsForRepairingAllWithoutCoordinatorArgument_ShouldCallRepairAllProperly() { // 测试方法：验证不指定coordinator参数时修复所有表，正确调用SchemaLoader.repairAll方法且coordinator参数为false
    // Arrange
    String schemaFile = "path_to_file"; // 定义schema文件路径变量
    String configFile = "path_to_config_file"; // 定义配置文件路径变量
    Map<String, String> options = ImmutableMap.of(DynamoAdmin.NO_BACKUP, noBackup.toString()); // 构建选项映射，仅包含DynamoDB禁用备份选项

    // Act
    commandLine.execute( // 执行命令行，传入修复所有表所需的各种参数（不包含--coordinator）
        "-f", schemaFile, // 指定schema文件路径（短选项）
        "--repair-all", // 指定修复所有操作标志
        "--config", configFile, // 指定配置文件路径
        "--no-backup"); // 指定禁用备份标志

    // Assert
    schemaLoaderMockedStatic.verify( // 验证SchemaLoader.repairAll静态方法是否被正确调用
        () -> // 验证lambda表达式中的方法调用
            SchemaLoader.repairAll( // 验证repairAll方法调用
                Paths.get(configFile), Paths.get(schemaFile), options, false, false)); // 验证调用参数：配置文件路径、schema文件路径、选项、coordinator标志为false、replication表标志为false
  }

  @Test
  public void
      call_WithProperArgumentsForRepairingAllWithCoordinatorArgument_ShouldCallRepairAllProperly() { // 测试方法：验证指定coordinator参数时修复所有表，正确调用SchemaLoader.repairAll方法且coordinator参数为true
    // Arrange
    String schemaFile = "path_to_file"; // 定义schema文件路径变量
    String configFile = "path_to_config_file"; // 定义配置文件路径变量
    Map<String, String> options = ImmutableMap.of(DynamoAdmin.NO_BACKUP, noBackup.toString()); // 构建选项映射，仅包含DynamoDB禁用备份选项

    // Act
    commandLine.execute( // 执行命令行，传入修复所有表所需的各种参数（包含--coordinator）
        "-f", schemaFile, // 指定schema文件路径（短选项）
        "--repair-all", // 指定修复所有操作标志
        "--config", configFile, // 指定配置文件路径
        "--coordinator", // 指定创建coordinator表标志
        "--no-backup"); // 指定禁用备份标志

    // Assert
    schemaLoaderMockedStatic.verify( // 验证SchemaLoader.repairAll静态方法是否被正确调用
        () -> // 验证lambda表达式中的方法调用
            SchemaLoader.repairAll( // 验证repairAll方法调用
                Paths.get(configFile), Paths.get(schemaFile), options, true, false)); // 验证调用参数：配置文件路径、schema文件路径、选项、coordinator标志为true、replication表标志为false
  }

  @Test
  public void
      call_WithProperArgumentsForRepairingAllWithReplicationTablesArgument_ShouldCallRepairAllProperly() { // 测试方法：验证指定replication-tables参数时修复所有表，正确调用SchemaLoader.repairAll方法且replicationTables参数为true
    // Arrange
    String schemaFile = "path_to_file"; // 定义schema文件路径变量
    String configFile = "path_to_config_file"; // 定义配置文件路径变量
    Map<String, String> options = ImmutableMap.of(DynamoAdmin.NO_BACKUP, noBackup.toString()); // 构建选项映射，仅包含DynamoDB禁用备份选项

    // Act
    commandLine.execute( // 执行命令行，传入修复所有表所需的各种参数（包含--replication-tables）
        "-f", // 指定schema文件路径参数名（短选项）
        schemaFile, // schema文件路径值
        "--repair-all", // 指定修复所有操作标志
        "--config", // 指定配置文件路径参数名
        configFile, // 配置文件路径值
        "--replication-tables", // 指定创建replication表标志
        "--no-backup"); // 指定禁用备份标志

    // Assert
    schemaLoaderMockedStatic.verify( // 验证SchemaLoader.repairAll静态方法是否被正确调用
        () -> // 验证lambda表达式中的方法调用
            SchemaLoader.repairAll( // 验证repairAll方法调用
                Paths.get(configFile), Paths.get(schemaFile), options, false, true)); // 验证调用参数：配置文件路径、schema文件路径、选项、coordinator标志为false、replication表标志为true
  }

  @Test
  public void call_forRepairingAllWithoutSchemaFile_ShouldThrowIllegalArgumentException() { // 测试方法：验证不指定schema文件时修复所有表，应该抛出异常并返回退出码1
    // Arrange
    String configFile = "path_to_config_file"; // 定义配置文件路径变量

    // Act
    int exitCode = // 定义退出码变量，接收命令行执行结果
        commandLine.execute("--repair-all", "--config", configFile, "--coordinator", "--no-backup"); // 执行命令行，传入修复所有表所需的各种参数（不包含schema文件路径）

    // Assert
    Assertions.assertThat(exitCode).isEqualTo(1); // 断言退出码等于1，表示执行失败
    schemaLoaderMockedStatic.verifyNoInteractions(); // 验证SchemaLoader的Mock对象没有任何交互，说明没有调用任何方法
  }

  @Test
  public void
      call_WithProperArgumentsForDeletingTablesWithoutSchemaFileArgument_ShouldCallUnloadProperly() { // 测试方法：验证不指定schema文件参数时删除表，正确调用SchemaLoader.unload方法且schemaFile参数为null
    // Arrange
    String configFile = "path_to_config_file"; // 定义配置文件路径变量

    // Act
    commandLine.execute( // 执行命令行，传入删除表所需的各种参数（不包含schema文件路径）
        "-D", // 指定删除操作标志
        "--config", configFile, // 指定配置文件路径
        "--coordinator"); // 指定删除coordinator表标志

    // Assert
    schemaLoaderMockedStatic.verify( // 验证SchemaLoader.unload静态方法是否被正确调用
        () -> SchemaLoader.unload(Paths.get(configFile), (Path) null, true, false)); // 验证调用参数：配置文件路径、schema文件路径为null、coordinator标志为true、replication表标志为false
  }

  @Test
  public void call_WithInvalidReplicationStrategy_ShouldExitWithErrorCode() { // 测试方法：验证使用无效的复制策略时，命令行应该返回使用错误退出码
    // Arrange
    String replicationStrategy = "InvalidStrategy"; // 定义无效的复制策略变量

    // Act
    int exitCode = // 定义退出码变量，接收命令行执行结果
        commandLine.execute( // 执行命令行，传入包含无效复制策略的参数
            "--config", // 指定配置文件路径参数名
            configFile, // 配置文件路径值
            "--replication-strategy", // 指定复制策略参数名
            replicationStrategy, // 复制策略值（无效值）
            "--compaction- strategy", // 指定压缩策略参数名（注意：这里有拼写错误，中间有空格）
            compactionStrategy, // 压缩策略值
            "--replication-factor", // 指定复制因子参数名
            replicationFactor, // 复制因子值
            "-f", // 指定schema文件路径参数名（短选项）
            schemaFile); // schema文件路径值

    // Assert
    Assertions.assertThat(exitCode).isEqualTo(ExitCode.USAGE); // 断言退出码等于USAGE，表示参数使用错误
    Assertions.assertThat(stringWriter.toString()) // 断言输出字符串
        .contains("Invalid value for option '--replication-strategy'"); // 验证输出包含"Invalid value for option '--replication-strategy'"错误信息
  }

  @Test
  public void call_WithInvalidCompactionStrategy_ShouldExitWithErrorCode() { // 测试方法：验证使用无效的压缩策略时，命令行应该返回使用错误退出码
    // Arrange
    String compactionStrategy = "INVALID"; // 定义无效的压缩策略变量

    // Act
    int exitCode = // 定义退出码变量，接收命令行执行结果
        commandLine.execute( // 执行命令行，传入包含无效压缩策略的参数
            "--config", // 指定配置文件路径参数名
            configFile, // 配置文件路径值
            "--replication-strategy", // 指定复制策略参数名
            replicationStrategy, // 复制策略值
            "--compaction-strategy", // 指定压缩策略参数名
            compactionStrategy, // 压缩策略值（无效值）
            "--replication-factor", // 指定复制因子参数名
            replicationFactor, // 复制因子值
            "-f", // 指定schema文件路径参数名（短选项）
            schemaFile); // schema文件路径值

    // Assert
    Assertions.assertThat(exitCode).isEqualTo(ExitCode.USAGE); // 断言退出码等于USAGE，表示参数使用错误
    Assertions.assertThat(stringWriter.toString()) // 断言输出字符串
        .contains("Invalid value for option '--compaction-strategy'"); // 验证输出包含"Invalid value for option '--compaction-strategy'"错误信息
  }

  @Test
  public void call_WithProperArgumentsForAlteringTablesWithOptions_ShouldAlterTablesProperly() { // 测试方法：验证使用正确参数和选项修改表时，正确调用SchemaLoader.alterTables方法
    // Arrange
    String schemaFile = "path_to_file"; // 定义schema文件路径变量
    String configFile = "path_to_config_file"; // 定义配置文件路径变量
    Map<String, String> options = ImmutableMap.of(DynamoAdmin.NO_SCALING, "true"); // 构建选项映射，包含DynamoDB禁用自动扩容选项

    // Act
    commandLine.execute( // 执行命令行，传入修改表所需的各种参数
        "-f", schemaFile, // 指定schema文件路径（短选项）
        "--config", configFile, // 指定配置文件路径
        "--no-scaling", // 指定禁用自动扩容标志
        "--alter"); // 指定修改表操作标志

    // Assert
    schemaLoaderMockedStatic.verify( // 验证SchemaLoader.alterTables静态方法是否被正确调用
        () -> SchemaLoader.alterTables(Paths.get(configFile), Paths.get(schemaFile), options)); // 验证调用参数：配置文件路径、schema文件路径、选项
  }

  @Test
  public void call_WithProperArgumentsForAlteringTables_ShouldAlterTablesProperly() { // 测试方法：验证使用正确参数修改表时，正确调用SchemaLoader.alterTables方法且选项为空Map
    // Arrange
    String schemaFile = "path_to_file"; // 定义schema文件路径变量
    String configFile = "path_to_config_file"; // 定义配置文件路径变量

    // Act
    commandLine.execute( // 执行命令行，传入修改表所需的各种参数（不包含额外选项）
        "-f", schemaFile, // 指定schema文件路径（短选项）
        "--config", configFile, // 指定配置文件路径
        "--alter"); // 指定修改表操作标志

    // Assert
    schemaLoaderMockedStatic.verify( // 验证SchemaLoader.alterTables静态方法是否被正确调用
        () -> // 验证lambda表达式中的方法调用
            SchemaLoader.alterTables( // 验证alterTables方法调用
                Paths.get(configFile), Paths.get(schemaFile), Collections.emptyMap())); // 验证调用参数：配置文件路径、schema文件路径、空选项Map
  }

  @Test
  public void call_forAlteringTablesWithoutSchemaFile_ShouldThrowIllegalArgumentException() { // 测试方法：验证不指定schema文件时修改表，应该抛出异常并返回退出码1
    // Arrange
    String configFile = "path_to_config_file"; // 定义配置文件路径变量

    // Act
    int exitCode = commandLine.execute("--alter", "--config", configFile); // 定义退出码变量，接收命令行执行结果

    // Assert
    Assertions.assertThat(exitCode).isEqualTo(1); // 断言退出码等于1，表示执行失败
    schemaLoaderMockedStatic.verifyNoInteractions(); // 验证SchemaLoader的Mock对象没有任何交互，说明没有调用任何方法
  }

  @Test
  public void call_ImportOptionGivenWithProperArguments_ShouldCallImportTableProperly() { // 测试方法：验证使用正确参数导入表时，正确调用SchemaLoader.importTables方法
    // Arrange
    String schemaFile = "path_to_file"; // 定义schema文件路径变量
    String configFile = "path_to_config_file"; // 定义配置文件路径变量
    Map<String, String> options = // 构建选项映射，包含Cassandra和DynamoDB的各种配置参数
        ImmutableMap.<String, String>builder() // 创建不可变Map的构建器
            .put(CassandraAdmin.REPLICATION_STRATEGY, replicationStrategy) // 添加Cassandra复制策略选项
            .put(CassandraAdmin.COMPACTION_STRATEGY, compactionStrategy) // 添加Cassandra压缩策略选项
            .put(CassandraAdmin.REPLICATION_FACTOR, replicationFactor) // 添加Cassandra复制因子选项
            .put(DynamoAdmin.REQUEST_UNIT, ru) // 添加DynamoDB请求单位选项
            .put(DynamoAdmin.NO_SCALING, noScaling.toString()) // 添加DynamoDB禁用自动扩容选项
            .put(DynamoAdmin.NO_BACKUP, noBackup.toString()) // 添加DynamoDB禁用备份选项
            .build(); // 构建不可变Map

    // Act
    commandLine.execute( // 执行命令行，传入导入表所需的各种参数
        "-f", // 指定schema文件路径参数名（短选项）
        schemaFile, // schema文件路径值
        "--import", // 指定导入操作标志
        "--config", // 指定配置文件路径参数名
        configFile, // 配置文件路径值
        "--replication-strategy", // 指定复制策略参数名
        replicationStrategy, // 复制策略值
        "--compaction-strategy", // 指定压缩策略参数名
        compactionStrategy, // 压缩策略值
        "--replication-factor", // 指定复制因子参数名
        replicationFactor, // 复制因子值
        "--ru", // 指定请求单位参数名
        ru, // 请求单位值
        "--no-scaling", // 指定禁用自动扩容标志
        "--no-backup"); // 指定禁用备份标志

    // Assert
    schemaLoaderMockedStatic.verify( // 验证SchemaLoader.importTables静态方法是否被正确调用
        () -> SchemaLoader.importTables(Paths.get(configFile), Paths.get(schemaFile), options)); // 验证调用参数：配置文件路径、schema文件路径、选项
  }

  @Test
  public void call_ImportOptionGivenWithoutSchemaFile_ShouldThrowIllegalArgumentException() { // 测试方法：验证不指定schema文件时导入表，应该抛出异常并返回退出码1
    // Arrange
    String configFile = "path_to_config_file"; // 定义配置文件路径变量

    // Act
    int exitCode = commandLine.execute("--import", "--config", configFile); // 定义退出码变量，接收命令行执行结果

    // Assert
    Assertions.assertThat(exitCode).isEqualTo(1); // 断言退出码等于1，表示执行失败
    schemaLoaderMockedStatic.verifyNoInteractions(); // 验证SchemaLoader的Mock对象没有任何交互，说明没有调用任何方法
  }

  @Test
  public void call_ImportOptionGivenWithCoordinatorArgument_ShouldThrowIllegalArgumentException() { // 测试方法：验证导入表时指定coordinator参数，应该抛出异常并返回退出码1（因为导入操作不支持coordinator表）
    // Arrange
    String schemaFile = "path_to_file"; // 定义schema文件路径变量
    String configFile = "path_to_config_file"; // 定义配置文件路径变量

    // Act
    int exitCode = // 定义退出码变量，接收命令行执行结果
        commandLine.execute("-f", schemaFile, "--import", "--config", configFile, "--coordinator"); // 执行命令行，传入导入表所需的参数（包含--coordinator）

    // Assert
    Assertions.assertThat(exitCode).isEqualTo(1); // 断言退出码等于1，表示执行失败
    schemaLoaderMockedStatic.verifyNoInteractions(); // 验证SchemaLoader的Mock对象没有任何交互，说明没有调用任何方法
  }

  @Test
  public void call_WithProperArgumentsForUpgrading_ShouldCallUpgradeProperly() { // 测试方法：验证使用正确参数升级时，正确调用SchemaLoader.upgrade方法
    // Arrange
    String configFile = "path_to_config_file"; // 定义配置文件路径变量
    Map<String, String> options = // 构建选项映射，包含Cassandra和DynamoDB的各种配置参数
        ImmutableMap.<String, String>builder() // 创建不可变Map的构建器
            .put(CassandraAdmin.REPLICATION_STRATEGY, replicationStrategy) // 添加Cassandra复制策略选项
            .put(CassandraAdmin.COMPACTION_STRATEGY, compactionStrategy) // 添加Cassandra压缩策略选项
            .put(CassandraAdmin.REPLICATION_FACTOR, replicationFactor) // 添加Cassandra复制因子选项
            .put(DynamoAdmin.REQUEST_UNIT, ru) // 添加DynamoDB请求单位选项
            .put(DynamoAdmin.NO_SCALING, noScaling.toString()) // 添加DynamoDB禁用自动扩容选项
            .put(DynamoAdmin.NO_BACKUP, noBackup.toString()) // 添加DynamoDB禁用备份选项
            .build(); // 构建不可变Map

    // Act
    commandLine.execute( // 执行命令行，传入升级所需的各种参数
        "--config", // 指定配置文件路径参数名
        configFile, // 配置文件路径值
        "--upgrade", // 指定升级操作标志
        "--replication-strategy", // 指定复制策略参数名
        replicationStrategy, // 复制策略值
        "--compaction-strategy", // 指定压缩策略参数名
        compactionStrategy, // 压缩策略值
        "--replication-factor", // 指定复制因子参数名
        replicationFactor, // 复制因子值
        "--ru", // 指定请求单位参数名
        ru, // 请求单位值
        "--no-scaling", // 指定禁用自动扩容标志
        "--no-backup", // 指定禁用备份标志
        "-f", // 指定schema文件路径参数名（短选项）
        schemaFile, // schema文件路径值
        "--coordinator"); // 指定coordinator标志

    // Assert
    schemaLoaderMockedStatic.verify(() -> SchemaLoader.upgrade(Paths.get(configFile), options)); // 验证SchemaLoader.upgrade静态方法是否被正确调用，参数为配置文件路径和选项
  }
}
