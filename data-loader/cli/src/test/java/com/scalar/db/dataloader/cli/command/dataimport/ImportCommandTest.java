package com.scalar.db.dataloader.cli.command.dataimport; // 导入ImportCommandTest类所在的包，即数据导入命令测试包

import static org.junit.jupiter.api.Assertions.assertEquals; // 导入JUnit5的静态断言方法assertEquals，用于验证两个值是否相等
import static org.junit.jupiter.api.Assertions.assertThrows; // 导入JUnit5的静态断言方法assertThrows，用于验证是否抛出指定类型的异常
import static org.junit.jupiter.api.Assertions.assertTrue; // 导入JUnit5的静态断言方法assertTrue，用于验证条件是否为真
import static org.mockito.Mockito.mock; // 导入Mockito的静态方法mock，用于创建模拟对象
import static org.mockito.Mockito.when; // 导入Mockito的静态方法when，用于设置模拟对象的行为

import com.scalar.db.api.DistributedTransactionManager; // 导入ScalarDB的分布式事务管理器接口
import com.scalar.db.dataloader.cli.ScalarDbMode; // 导入ScalarDB模式枚举，用于区分STORAGE和TRANSACTION模式
import com.scalar.db.dataloader.core.FileFormat; // 导入文件格式枚举，支持JSON和CSV等格式
import com.scalar.db.dataloader.core.dataimport.ImportMode; // 导入导入模式枚举，支持INSERT、UPSERT等模式
import com.scalar.db.service.TransactionFactory; // 导入事务工厂接口，用于创建事务管理器实例
import java.io.IOException; // 导入Java IO异常类，用于处理文件操作异常
import java.nio.file.Files; // 导入Java NIO文件工具类，提供文件操作静态方法
import java.nio.file.Path; // 导入Java NIO路径接口，用于表示文件系统路径
import java.util.stream.Stream; // 导入Java流接口，用于支持函数式操作
import org.junit.jupiter.api.AfterEach; // 导入JUnit5的AfterEach注解，用于在每个测试方法后执行清理操作
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，用于在每个测试方法前执行初始化操作
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，用于标记测试方法
import org.junit.jupiter.api.io.TempDir; // 导入JUnit5的TempDir注解，用于创建临时目录
import org.slf4j.Logger; // 导入SLF4J日志接口，用于日志记录
import org.slf4j.LoggerFactory; // 导入SLF4J日志工厂类，用于获取Logger实例
import picocli.CommandLine; // 导入PicoCLI命令行框架，用于解析命令行参数

public class ImportCommandTest { // ImportCommandTest类：测试ImportCommand的单元测试类，主要验证导入命令的各种场景

  private static final Logger LOGGER = LoggerFactory.getLogger(ImportCommandTest.class); // 使用SLF4J创建日志记录器，用于记录测试过程中的错误信息
  @TempDir Path tempDir; // 使用JUnit5的TempDir注解创建临时目录，用于测试文件操作

  private ImportCommand importCommand; // 声明ImportCommand实例变量，用于测试导入命令的各种功能

  @BeforeEach // JUnit5注解，在每个测试方法执行前运行
  void setUp() { // setUp方法：初始化测试环境，创建ImportCommand实例并配置命令行规范
    importCommand = new ImportCommand(); // 创建ImportCommand实例
    CommandLine cmd = new CommandLine(importCommand); // 使用PicoCLI创建命令行对象，绑定ImportCommand
    // Parse empty args to properly initialize spec.commandLine() reference // 解析空参数以正确初始化spec.commandLine()引用
    try { // 开始try块，捕获解析异常
      cmd.parseArgs(); // 解析空参数，初始化命令行规范
    } catch (Exception e) { // 捕获所有异常
      // Ignore parse errors for missing required options - we'll set fields directly in tests // 忽略缺少必需选项的解析错误，我们将在测试中直接设置字段
    }
    importCommand.spec = cmd.getCommandSpec(); // 设置ImportCommand的spec字段，保存命令行规范引用
  }

  @AfterEach // JUnit5注解，在每个测试方法执行后运行
  public void cleanup() throws IOException { // cleanup方法：清理测试环境，删除临时目录中的所有文件
    cleanUpTempDir(); // 调用清理临时目录的方法
  }

  @Test // JUnit5注解，标记测试方法
  void call_WithoutValidConfigFile_ShouldThrowException() throws Exception { // 测试方法：验证当配置文件无效时，call方法应抛出IllegalArgumentException异常
    Path configFile = tempDir.resolve("config.properties"); // 在临时目录中创建配置文件路径
    Files.createFile(configFile); // 创建空的配置文件
    Path importFile = tempDir.resolve("import.json"); // 在临时目录中创建导入文件路径
    Files.createFile(importFile); // 创建空的导入文件
    importCommand.configFilePath = configFile.toString(); // 设置配置文件路径
    importCommand.namespace = "sample"; // 设置命名空间为sample
    importCommand.tableName = "table"; // 设置表名为table
    importCommand.sourceFileFormat = FileFormat.JSON; // 设置源文件格式为JSON
    importCommand.sourceFilePath = importFile.toString(); // 设置源文件路径
    importCommand.importMode = ImportMode.UPSERT; // 设置导入模式为UPSERT
    importCommand.dataChunkSize = 100; // 设置数据块大小为100
    importCommand.transactionSize = 10; // 设置事务大小为10
    importCommand.maxThreads = 4; // 设置最大线程数为4
    importCommand.dataChunkQueueSize = 64; // 设置数据块队列大小为64
    assertThrows(IllegalArgumentException.class, () -> importCommand.call()); // 断言调用call方法会抛出IllegalArgumentException异常
  }

  private void cleanUpTempDir() throws IOException { // 私有方法：清理临时目录中的所有文件
    try (Stream<Path> paths = Files.list(tempDir)) { // 使用try-with-resources列出临时目录中的所有文件
      paths.forEach(this::deleteFile); // 遍历文件流，删除每个文件
    }
  }

  private void deleteFile(Path file) { // 私有方法：删除指定文件，如果删除失败则记录错误日志
    try { // 开始try块，捕获IO异常
      Files.deleteIfExists(file); // 如果文件存在则删除
    } catch (IOException e) { // 捕获IO异常
      LOGGER.error("Failed to delete file: {}", file, e); // 记录删除失败的错误日志
    }
  }

  @Test // JUnit5注解，标记测试方法
  void call_withBothThreadsAndMaxThreads_shouldThrowException() throws Exception { // 测试方法：验证同时指定已废弃的--threads和新的--max-threads选项时应抛出异常
    Path configFile = tempDir.resolve("config.properties"); // 在临时目录中创建配置文件路径
    Files.createFile(configFile); // 创建空的配置文件
    Path importFile = tempDir.resolve("import.json"); // 在临时目录中创建导入文件路径
    Files.createFile(importFile); // 创建空的导入文件

    // Simulate command line parsing with both deprecated and new options // 模拟同时使用已废弃和新选项的命令行解析
    String[] args = { // 定义命令行参数数组
      "--config", configFile.toString(), // 配置文件路径
      "--file", importFile.toString(), // 导入文件路径
      "--namespace", "sample", // 命名空间
      "--table", "table", // 表名
      "--threads", "8", // 已废弃的线程数选项
      "--max-threads", "16" // 新的最大线程数选项
    };
    ImportCommand command = new ImportCommand(); // 创建新的ImportCommand实例
    CommandLine cmd = new CommandLine(command); // 创建命令行对象
    // Parse args - this will trigger our validation // 解析参数，这将触发我们的验证逻辑
    cmd.parseArgs(args); // 解析命令行参数

    // Now call the command, which should throw the validation error // 现在调用命令，应该抛出验证错误
    CommandLine.ParameterException thrown = // 捕获抛出的ParameterException
        assertThrows( // 断言会抛出异常
            CommandLine.ParameterException.class, // 期望的异常类型
            command::call, // 调用call方法
            "Expected to throw ParameterException when both deprecated and new options are specified"); // 异常消息
    assertTrue( // 断言异常消息包含特定内容
        thrown // 异常对象
            .getMessage() // 获取异常消息
            .contains( // 检查是否包含
                "Cannot specify both deprecated option '--threads' and new option '--max-threads'")); // 期望的错误消息
  }

  @Test // JUnit5注解，标记测试方法
  void call_withOnlyDeprecatedThreads_shouldApplyValue() throws Exception { // 测试方法：验证只指定已废弃的--threads选项时，值应正确应用到maxThreads
    Path configFile = tempDir.resolve("config.properties"); // 在临时目录中创建配置文件路径
    Files.createFile(configFile); // 创建空的配置文件
    Path importFile = tempDir.resolve("import.json"); // 在临时目录中创建导入文件路径
    Files.createFile(importFile); // 创建空的导入文件

    // Simulate command line parsing with only deprecated option // 模拟只使用已废弃选项的命令行解析
    String[] args = { // 定义命令行参数数组
      "--config", configFile.toString(), // 配置文件路径
      "--file", importFile.toString(), // 导入文件路径
      "--namespace", "sample", // 命名空间
      "--table", "table", // 表名
      "--threads", "12" // 已废弃的线程数选项
    };
    ImportCommand command = new ImportCommand(); // 创建新的ImportCommand实例
    CommandLine cmd = new CommandLine(command); // 创建命令行对象
    cmd.parseArgs(args); // 解析命令行参数

    // Verify the deprecated value was parsed // 验证已废弃的值已被正确解析
    assertEquals(12, command.threadsDeprecated); // 断言threadsDeprecated的值为12

    // Apply deprecated options (this is what the command does after validation) // 应用已废弃的选项（这是命令在验证后执行的操作）
    command.applyDeprecatedOptions(); // 调用应用已废弃选项的方法

    // Verify the value was applied to maxThreads // 验证值已应用到maxThreads
    assertEquals(12, command.maxThreads); // 断言maxThreads的值为12
  }

  @Test // JUnit5注解，标记测试方法
  void call_withBothLogSuccessAndEnableLogSuccess_shouldThrowException() throws Exception { // 测试方法：验证同时指定已废弃的--log-success和新的--enable-log-success选项时应抛出异常
    Path configFile = tempDir.resolve("config.properties"); // 在临时目录中创建配置文件路径
    Files.createFile(configFile); // 创建空的配置文件
    Path importFile = tempDir.resolve("import.json"); // 在临时目录中创建导入文件路径
    Files.createFile(importFile); // 创建空的导入文件

    // Simulate command line parsing with both deprecated and new options // 模拟同时使用已废弃和新选项的命令行解析
    String[] args = {"--file", importFile.toString(), "--log-success", "--enable-log-success"}; // 定义命令行参数数组
    ImportCommand command = new ImportCommand(); // 创建新的ImportCommand实例
    CommandLine cmd = new CommandLine(command); // 创建命令行对象
    // Parse args - this will trigger our validation // 解析参数，这将触发我们的验证逻辑
    cmd.parseArgs(args); // 解析命令行参数

    // Now call the command, which should throw the validation error // 现在调用命令，应该抛出验证错误
    CommandLine.ParameterException thrown = // 捕获抛出的ParameterException
        assertThrows( // 断言会抛出异常
            CommandLine.ParameterException.class, // 期望的异常类型
            command::call, // 调用call方法
            "Expected to throw ParameterException when both deprecated and new options are specified"); // 异常消息
    assertTrue( // 断言异常消息包含特定内容
        thrown // 异常对象
            .getMessage() // 获取异常消息
            .contains( // 检查是否包含
                "Cannot specify both deprecated option '--log-success' and new option '--enable-log-success'")); // 期望的错误消息
  }

  @Test // JUnit5注解，标记测试方法
  void call_withOnlyDeprecatedLogSuccess_shouldApplyValue() throws Exception { // 测试方法：验证只指定已废弃的--log-success选项时，值应正确应用到enableLogSuccessRecords
    Path configFile = tempDir.resolve("config.properties"); // 在临时目录中创建配置文件路径
    Files.createFile(configFile); // 创建空的配置文件
    Path importFile = tempDir.resolve("import.json"); // 在临时目录中创建导入文件路径
    Files.createFile(importFile); // 创建空的导入文件

    // Simulate command line parsing with only deprecated option // 模拟只使用已废弃选项的命令行解析
    String[] args = {"--file", importFile.toString(), "--log-success"}; // 定义命令行参数数组
    ImportCommand command = new ImportCommand(); // 创建新的ImportCommand实例
    CommandLine cmd = new CommandLine(command); // 创建命令行对象
    cmd.parseArgs(args); // 解析命令行参数

    // Verify the deprecated value was parsed // 验证已废弃的值已被正确解析
    assertTrue(command.logSuccessRecordsDeprecated); // 断言logSuccessRecordsDeprecated为true

    // Apply deprecated options (this is what the command does after validation) // 应用已废弃的选项（这是命令在验证后执行的操作）
    command.applyDeprecatedOptions(); // 调用应用已废弃选项的方法

    // Verify the value was applied to enable-log-success // 验证值已应用到enable-log-success
    assertTrue(command.enableLogSuccessRecords); // 断言enableLogSuccessRecords为true
  }

  @Test // JUnit5注解，标记测试方法
  void call_withEnableLogSuccess_shouldSetToTrueWithoutValue() throws Exception { // 测试方法：验证使用新的--enable-log-success选项时，无需提供值即可设置为true
    Path importFile = tempDir.resolve("import.json"); // 在临时目录中创建导入文件路径
    Files.createFile(importFile); // 创建空的导入文件

    // Simulate command line parsing with the new flag without providing true/false value // 模拟使用新标志但不提供true/false值的命令行解析
    String[] args = {"--file", importFile.toString(), "--enable-log-success"}; // 定义命令行参数数组
    ImportCommand command = new ImportCommand(); // 创建新的ImportCommand实例
    CommandLine cmd = new CommandLine(command); // 创建命令行对象
    cmd.parseArgs(args); // 解析命令行参数

    // Verify the flag was parsed correctly without requiring a value // 验证标志已被正确解析，无需提供值
    assertTrue(command.enableLogSuccessRecords); // 断言enableLogSuccessRecords为true
  }

  @Test // JUnit5注解，标记测试方法
  void call_withEnableLogSuccessShortForm_shouldSetToTrueWithoutValue() throws Exception { // 测试方法：验证使用--enable-log-success的简写形式-ls时，无需提供值即可设置为true
    Path importFile = tempDir.resolve("import.json"); // 在临时目录中创建导入文件路径
    Files.createFile(importFile); // 创建空的导入文件

    // Simulate command line parsing with the short form flag without providing true/false value // 模拟使用简写形式标志但不提供true/false值的命令行解析
    String[] args = {"--file", importFile.toString(), "-ls"}; // 定义命令行参数数组，使用简写形式-ls
    ImportCommand command = new ImportCommand(); // 创建新的ImportCommand实例
    CommandLine cmd = new CommandLine(command); // 创建命令行对象
    cmd.parseArgs(args); // 解析命令行参数

    // Verify the short form flag was parsed correctly without requiring a value // 验证简写形式标志已被正确解析，无需提供值
    assertTrue(command.enableLogSuccessRecords); // 断言enableLogSuccessRecords为true
  }

  @Test // JUnit5注解，标记测试方法
  void call_withMaxThreadsSpecified_shouldUseSpecifiedValue() { // 测试方法：验证指定--max-threads选项时，应使用指定的值
    // Simulate command line parsing with --max-threads // 模拟使用--max-threads选项的命令行解析
    String[] args = { // 定义命令行参数数组
      "--config", "scalardb.properties", // 配置文件路径
      "--file", "import.json", // 导入文件路径
      "--namespace", "scalar", // 命名空间
      "--table", "asset", // 表名
      "--max-threads", "8" // 最大线程数
    };
    ImportCommand command = new ImportCommand(); // 创建新的ImportCommand实例
    CommandLine cmd = new CommandLine(command); // 创建命令行对象
    cmd.parseArgs(args); // 解析命令行参数

    // Verify the value was parsed // 验证值已被正确解析
    assertEquals(8, command.maxThreads); // 断言maxThreads的值为8
  }

  @Test // JUnit5注解，标记测试方法
  void call_withoutMaxThreads_shouldDefaultToAvailableProcessors() { // 测试方法：验证未指定--max-threads选项时，应默认使用可用的处理器数量
    // Simulate command line parsing without --max-threads // 模拟不使用--max-threads选项的命令行解析
    String[] args = { // 定义命令行参数数组
      "--config", "scalardb.properties", // 配置文件路径
      "--file", "import.json", // 导入文件路径
      "--namespace", "scalar", // 命名空间
      "--table", "asset" // 表名
    };
    ImportCommand command = new ImportCommand(); // 创建新的ImportCommand实例
    CommandLine cmd = new CommandLine(command); // 创建命令行对象
    cmd.parseArgs(args); // 解析命令行参数

    // Verify maxThreads is null before validation // 验证在验证之前maxThreads为null
    assertEquals(null, command.maxThreads); // 断言maxThreads为null

    // Simulate what happens in call() after validation // 模拟call()中验证后发生的事情
    command.spec = cmd.getCommandSpec(); // 设置命令规范
    command.applyDeprecatedOptions(); // 应用已废弃的选项
    if (command.maxThreads == null) { // 如果maxThreads为null
      command.maxThreads = Runtime.getRuntime().availableProcessors(); // 设置为可用的处理器数量
    }

    // Verify it was set to available processors // 验证已设置为可用的处理器数量
    assertEquals(Runtime.getRuntime().availableProcessors(), command.maxThreads); // 断言maxThreads等于可用处理器数量
  }

  @Test // JUnit5注解，标记测试方法
  void validateTransactionMode_withUnsupportedOperation_shouldThrowException() throws Exception { // 测试方法：验证当事务模式不支持时，validateTransactionMode方法应抛出包含特定消息的异常
    // Arrange - Mock TransactionFactory to throw UnsupportedOperationException // 准备：模拟TransactionFactory抛出UnsupportedOperationException
    TransactionFactory mockFactory = mock(TransactionFactory.class); // 创建TransactionFactory的模拟对象
    DistributedTransactionManager mockManager = mock(DistributedTransactionManager.class); // 创建DistributedTransactionManager的模拟对象

    when(mockFactory.getTransactionManager()).thenReturn(mockManager); // 设置模拟工厂返回模拟管理器
    when(mockManager.startReadOnly()) // 设置模拟管理器的startReadOnly方法
        .thenThrow(new UnsupportedOperationException("Transaction mode is not supported")); // 抛出UnsupportedOperationException

    ImportCommand command = new ImportCommand(); // 创建新的ImportCommand实例
    CommandLine cmd = new CommandLine(command); // 创建命令行对象
    command.spec = cmd.getCommandSpec(); // 设置命令规范
    command.scalarDbMode = ScalarDbMode.TRANSACTION; // 设置ScalarDB模式为TRANSACTION

    // Act & Assert // 执行并断言
    CommandLine.ParameterException thrown = // 捕获抛出的ParameterException
        assertThrows( // 断言会抛出异常
            CommandLine.ParameterException.class, // 期望的异常类型
            () -> command.validateTransactionMode(mockFactory)); // 调用validateTransactionMode方法

    assertTrue(thrown.getMessage().contains("TRANSACTION mode is not compatible")); // 断言异常消息包含"TRANSACTION mode is not compatible"
  }

  @Test // JUnit5注解，标记测试方法
  void validateTransactionMode_withOtherException_shouldThrowException() throws Exception { // 测试方法：验证当发生其他异常时，validateTransactionMode方法应抛出包含失败原因的异常
    // Arrange - Mock TransactionFactory to throw a different exception // 准备：模拟TransactionFactory抛出不同的异常
    TransactionFactory mockFactory = mock(TransactionFactory.class); // 创建TransactionFactory的模拟对象
    DistributedTransactionManager mockManager = mock(DistributedTransactionManager.class); // 创建DistributedTransactionManager的模拟对象

    when(mockFactory.getTransactionManager()).thenReturn(mockManager); // 设置模拟工厂返回模拟管理器
    when(mockManager.startReadOnly()).thenThrow(new RuntimeException("Connection failed")); // 设置模拟管理器的startReadOnly方法抛出RuntimeException

    ImportCommand command = new ImportCommand(); // 创建新的ImportCommand实例
    CommandLine cmd = new CommandLine(command); // 创建命令行对象
    command.spec = cmd.getCommandSpec(); // 设置命令规范
    command.scalarDbMode = ScalarDbMode.TRANSACTION; // 设置ScalarDB模式为TRANSACTION

    // Act & Assert // 执行并断言
    CommandLine.ParameterException thrown = // 捕获抛出的ParameterException
        assertThrows( // 断言会抛出异常
            CommandLine.ParameterException.class, // 期望的异常类型
            () -> command.validateTransactionMode(mockFactory)); // 调用validateTransactionMode方法

    assertTrue(thrown.getMessage().contains("Failed to validate TRANSACTION mode")); // 断言异常消息包含"Failed to validate TRANSACTION mode"
    assertTrue(thrown.getMessage().contains("Connection failed")); // 断言异常消息包含"Connection failed"
  }
}