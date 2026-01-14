package com.scalar.db.dataloader.cli.command.dataexport; // 定义导出命令测试类的包路径，位于dataexport子包中

import static org.junit.jupiter.api.Assertions.assertEquals; // 导入JUnit5的断言工具类，用于验证期望值与实际值相等
import static org.junit.jupiter.api.Assertions.assertFalse; // 导入JUnit5的断言工具类，用于验证条件为false
import static org.junit.jupiter.api.Assertions.assertThrows; // 导入JUnit5的断言工具类，用于验证代码抛出指定异常
import static org.junit.jupiter.api.Assertions.assertTrue; // 导入JUnit5的断言工具类，用于验证条件为true

import com.scalar.db.dataloader.core.DataLoaderError; // 导入数据加载器错误类，用于定义错误消息常量
import com.scalar.db.dataloader.core.FileFormat; // 导入文件格式枚举类，定义支持的输出文件格式（如JSON、CSV等）
import java.io.File; // 导入Java IO文件类，用于文件操作
import java.nio.file.Paths; // 导入NIO路径工具类，用于处理文件路径
import org.junit.jupiter.api.AfterEach; // 导入JUnit5的AfterEach注解，用于在每个测试方法执行后执行清理操作
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，用于在每个测试方法执行前执行初始化操作
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import picocli.CommandLine; // 导入Picocli命令行解析框架，用于解析命令行参数

class ExportCommandTest { // 导出命令测试类，负责测试ExportCommand的各种行为和边界条件

  private ExportCommand exportCommand; // 声明导出命令实例，用于在测试中调用和验证导出功能

  @BeforeEach // 标记此方法在每个测试方法执行前运行，用于初始化测试环境
  void setUp() { // 测试前置设置方法，创建并初始化ExportCommand实例
    exportCommand = new ExportCommand(); // 创建新的导出命令实例，确保每个测试都有干净的初始状态
    CommandLine cmd = new CommandLine(exportCommand); // 使用Picocli创建命令行对象，绑定到导出命令实例
    // Parse empty args to properly initialize spec.commandLine() reference // 解析空参数以正确初始化spec.commandLine()引用，避免后续调用时出现空指针
    try { // 尝试执行解析操作，捕获可能的异常
      cmd.parseArgs(); // 解析空的命令行参数，触发Picocli的初始化逻辑
    } catch (Exception e) { // 捕获解析过程中可能抛出的异常
      // Ignore parse errors for missing required options - we'll set fields directly in tests // 忽略缺少必需选项的解析错误，因为测试中会直接设置字段值
    } // 结束异常捕获块
    exportCommand.spec = cmd.getCommandSpec(); // 将命令规范对象赋值给导出命令的spec字段，确保后续验证逻辑可以正常工作
  } // 结束setUp方法

  @AfterEach // 标记此方法在每个测试方法执行后运行，用于清理测试环境
  void removeFileIfCreated() { // 清理方法，删除测试过程中生成的文件
    // To remove generated file if it is present // 如果生成的文件存在则删除它，避免测试残留影响其他测试
    String filePath = Paths.get("").toAbsolutePath() + "/sample.json"; // 构建生成的sample.json文件的绝对路径
    File file = new File(filePath); // 创建文件对象，指向可能生成的测试文件
    if (file.exists()) { // 检查文件是否存在，避免删除不存在的文件
      file.deleteOnExit(); // 注册文件在JVM退出时删除，确保测试结束后清理临时文件
    } // 结束文件存在性检查
  } // 结束removeFileIfCreated方法

  @Test // 标记此方法为测试方法，验证空配置文件路径时的异常处理
  void call_withBlankScalarDBConfigurationFile_shouldThrowException() { // 测试方法：当ScalarDB配置文件路径为空时应抛出异常
    exportCommand.configFilePath = ""; // 设置配置文件路径为空字符串，模拟无效输入
    exportCommand.dataChunkSize = 100; // 设置数据块大小为100，控制每次读取的数据量
    exportCommand.maxThreads = 4; // 设置最大线程数为4，用于并发导出
    exportCommand.namespace = "scalar"; // 设置命名空间为"scalar"，指定要导出的数据库命名空间
    exportCommand.table = "asset"; // 设置表名为"asset"，指定要导出的数据表
    exportCommand.outputDirectory = ""; // 设置输出目录为空字符串，使用当前目录
    exportCommand.outputFileName = "sample.json"; // 设置输出文件名为"sample.json"，指定导出文件的名称
    exportCommand.outputFormat = FileFormat.JSON; // 设置输出格式为JSON，指定导出文件的格式类型
    IllegalArgumentException thrown = // 声明异常变量，用于捕获抛出的非法参数异常
        assertThrows( // 断言方法，验证执行call()方法时会抛出指定类型的异常
            IllegalArgumentException.class, // 指定期望抛出的异常类型为非法参数异常
            exportCommand::call, // 使用方法引用调用导出命令的call方法，触发异常
            "Expected to throw FileNotFound exception as configuration path is invalid"); // 提供断言失败时的错误消息
    assertEquals(DataLoaderError.CONFIG_FILE_PATH_BLANK.buildMessage(), thrown.getMessage()); // 验证异常消息是否为配置文件路径为空的错误消息
  } // 结束测试方法

  @Test // 标记此方法为测试方法，验证无效配置文件时的返回值
  void call_withInvalidScalarDBConfigurationFile_shouldReturnOne() throws Exception { // 测试方法：当ScalarDB配置文件无效时应返回1（错误退出码）
    exportCommand.configFilePath = "scalardb.properties"; // 设置配置文件路径为scalardb.properties，模拟不存在的文件
    exportCommand.dataChunkSize = 100; // 设置数据块大小为100，控制每次读取的数据量
    exportCommand.maxThreads = 4; // 设置最大线程数为4，用于并发导出
    exportCommand.namespace = "scalar"; // 设置命名空间为"scalar"，指定要导出的数据库命名空间
    exportCommand.table = "asset"; // 设置表名为"asset"，指定要导出的数据表
    exportCommand.outputDirectory = ""; // 设置输出目录为空字符串，使用当前目录
    exportCommand.outputFileName = "sample.json"; // 设置输出文件名为"sample.json"，指定导出文件的名称
    exportCommand.outputFormat = FileFormat.JSON; // 设置输出格式为JSON，指定导出文件的格式类型
    assertEquals(1, exportCommand.call()); // 断言call方法返回值为1，表示配置文件无效导致的错误退出码
  } // 结束测试方法

  @Test // 标记此方法为测试方法，验证同时使用已弃用的start-exclusive和新的start-inclusive选项时的异常处理
  void call_withBothStartExclusiveAndStartInclusive_shouldThrowException() { // 测试方法：同时使用start-exclusive和start-inclusive选项时应抛出异常
    assertBothDeprecatedAndNewOptionsThrowException( // 调用辅助方法验证同时使用已弃用和新选项时的异常
        "--start-exclusive=false", // 传入已弃用的start-exclusive选项参数
        "--start-inclusive=false", // 传入新的start-inclusive选项参数
        "--start-exclusive", // 传入已弃用选项的名称，用于错误消息验证
        "--start-inclusive"); // 传入新选项的名称，用于错误消息验证
  } // 结束测试方法

  @Test // 标记此方法为测试方法，验证同时使用已弃用的end-exclusive和新的end-inclusive选项时的异常处理
  void call_withBothEndExclusiveAndEndInclusive_shouldThrowException() { // 测试方法：同时使用end-exclusive和end-inclusive选项时应抛出异常
    assertBothDeprecatedAndNewOptionsThrowException( // 调用辅助方法验证同时使用已弃用和新选项时的异常
        "--end-exclusive=false", "--end-inclusive=false", "--end-exclusive", "--end-inclusive"); // 传入end相关的选项参数和名称
  } // 结束测试方法

  /**
   * Helper method to test that using both deprecated and new options together throws an exception. // 辅助方法，用于测试同时使用已弃用和新选项时是否抛出异常
   * // 空行，不添加注释
   * @param deprecatedOptionArg the deprecated option with value (e.g., "--start-exclusive=false") // 已弃用选项参数，包含选项名和值
   * @param newOptionArg the new option with value (e.g., "--start-inclusive=false") // 新选项参数，包含选项名和值
   * @param deprecatedOptionName the deprecated option name for error message verification // 已弃用选项名称，用于验证错误消息
   * @param newOptionName the new option name for error message verification // 新选项名称，用于验证错误消息
   */ // 结束JavaDoc注释
  private void assertBothDeprecatedAndNewOptionsThrowException( // 私有辅助方法，验证同时使用已弃用和新选项时的异常处理
      String deprecatedOptionArg, // 已弃用选项参数，包含选项名和值
      String newOptionArg, // 新选项参数，包含选项名和值
      String deprecatedOptionName, // 已弃用选项名称，用于错误消息验证
      String newOptionName) { // 新选项名称，用于错误消息验证
    // Simulate command line parsing with both deprecated and new options // 模拟同时使用已弃用和新选项的命令行解析
    String[] args = { // 创建命令行参数数组，包含配置和选项
      "--config", // 配置文件选项前缀
      "scalardb.properties", // 配置文件路径
      "--namespace", // 命名空间选项前缀
      "scalar", // 命名空间名称
      "--table", // 表名选项前缀
      "asset", // 表名
      "--format", // 格式选项前缀
      "JSON", // 输出格式
      deprecatedOptionArg, // 已弃用选项参数（如--start-exclusive=false）
      newOptionArg // 新选项参数（如--start-inclusive=false）
    }; // 结束参数数组定义
    ExportCommand command = new ExportCommand(); // 创建新的导出命令实例
    CommandLine cmd = new CommandLine(command); // 创建Picocli命令行对象，绑定到导出命令实例
    cmd.parseArgs(args); // 解析命令行参数，填充导出命令的字段

    // Now call the command, which should throw the validation error // 现在调用命令，应该抛出验证错误
    CommandLine.ParameterException thrown = // 声明参数异常变量，用于捕获抛出的异常
        assertThrows( // 断言方法，验证执行call()方法时会抛出参数异常
            CommandLine.ParameterException.class, // 指定期望抛出的异常类型为参数异常
            command::call, // 使用方法引用调用导出命令的call方法，触发异常
            "Expected to throw ParameterException when both deprecated and new options are specified"); // 提供断言失败时的错误消息
    assertTrue( // 断言异常消息包含特定的错误提示
        thrown // 获取抛出的异常对象
            .getMessage() // 获取异常消息
            .contains( // 验证消息是否包含指定文本
                "Cannot specify both deprecated option '" // 错误消息前缀：不能同时指定已弃用选项
                    + deprecatedOptionName // 拼接已弃用选项名称
                    + "' and new option '" // 错误消息中间：和新选项
                    + newOptionName // 拼接新选项名称
                    + "'")); // 错误消息后缀：闭合引号
  } // 结束辅助方法

  @Test // 标记此方法为测试方法，验证仅使用已弃用的start-exclusive选项时的值转换逻辑
  void call_withOnlyDeprecatedStartExclusive_shouldApplyInvertedValue() { // 测试方法：仅使用已弃用的start-exclusive选项时应应用反转值
    // Simulate command line parsing with only deprecated option // 模拟仅使用已弃用选项的命令行解析
    String[] args = { // 创建命令行参数数组
      "--config", // 配置文件选项前缀
      "scalardb.properties", // 配置文件路径
      "--namespace", // 命名空间选项前缀
      "scalar", // 命名空间名称
      "--table", // 表名选项前缀
      "asset", // 表名
      "--format", // 格式选项前缀
      "JSON", // 输出格式
      "--start-exclusive=true" // 已弃用的start-exclusive选项，设置为true
    }; // 结束参数数组定义
    ExportCommand command = new ExportCommand(); // 创建新的导出命令实例
    CommandLine cmd = new CommandLine(command); // 创建Picocli命令行对象，绑定到导出命令实例
    cmd.parseArgs(args); // 解析命令行参数，填充导出命令的字段

    // Verify the deprecated value was parsed // 验证已弃用的值已被正确解析
    assertTrue(command.startExclusiveDeprecated); // 断言startExclusiveDeprecated字段为true

    // Apply deprecated options (this is what the command does after validation) // 应用已弃用选项（这是命令在验证后执行的操作）
    command.applyDeprecatedOptions(); // 调用applyDeprecatedOptions方法，将已弃用选项的值转换为新选项的值

    // Verify the value was applied with inverted logic // 验证值应用了反转逻辑
    // start-exclusive=true should become start-inclusive=false // start-exclusive=true应该转换为start-inclusive=false
    assertFalse(command.scanStartInclusive); // 断言scanStartInclusive字段为false，验证反转逻辑正确
  } // 结束测试方法

  @Test // 标记此方法为测试方法，验证仅使用已弃用的end-exclusive选项时的值转换逻辑
  void call_withOnlyDeprecatedEndExclusive_shouldApplyInvertedValue() { // 测试方法：仅使用已弃用的end-exclusive选项时应应用反转值
    // Simulate command line parsing with only deprecated option // 模拟仅使用已弃用选项的命令行解析
    String[] args = { // 创建命令行参数数组
      "--config", // 配置文件选项前缀
      "scalardb.properties", // 配置文件路径
      "--namespace", // 命名空间选项前缀
      "scalar", // 命名空间名称
      "--table", // 表名选项前缀
      "asset", // 表名
      "--format", // 格式选项前缀
      "JSON", // 输出格式
      "--end-exclusive=false" // 已弃用的end-exclusive选项，设置为false
    }; // 结束参数数组定义
    ExportCommand command = new ExportCommand(); // 创建新的导出命令实例
    CommandLine cmd = new CommandLine(command); // 创建Picocli命令行对象，绑定到导出命令实例
    cmd.parseArgs(args); // 解析命令行参数，填充导出命令的字段

    // Verify the deprecated value was parsed // 验证已弃用的值已被正确解析
    assertFalse(command.endExclusiveDeprecated); // 断言endExclusiveDeprecated字段为false

    // Apply deprecated options (this is what the command does after validation) // 应用已弃用选项（这是命令在验证后执行的操作）
    command.applyDeprecatedOptions(); // 调用applyDeprecatedOptions方法，将已弃用选项的值转换为新选项的值

    // Verify the value was applied with inverted logic // 验证值应用了反转逻辑
    // end-exclusive=false should become end-inclusive=true // end-exclusive=false应该转换为end-inclusive=true
    assertTrue(command.scanEndInclusive); // 断言scanEndInclusive字段为true，验证反转逻辑正确
  } // 结束测试方法

  @Test // 标记此方法为测试方法，验证仅使用已弃用的threads选项时的值应用逻辑
  void call_withOnlyDeprecatedThreads_shouldApplyValue() { // 测试方法：仅使用已弃用的threads选项时应应用该值
    // Simulate command line parsing with only deprecated option // 模拟仅使用已弃用选项的命令行解析
    String[] args = { // 创建命令行参数数组
      "--config", // 配置文件选项前缀
      "scalardb.properties", // 配置文件路径
      "--namespace", // 命名空间选项前缀
      "scalar", // 命名空间名称
      "--table", // 表名选项前缀
      "asset", // 表名
      "--format", // 格式选项前缀
      "JSON", // 输出格式
      "--threads", // 已弃用的threads选项前缀
      "12" // 线程数设置为12
    }; // 结束参数数组定义
    ExportCommand command = new ExportCommand(); // 创建新的导出命令实例
    CommandLine cmd = new CommandLine(command); // 创建Picocli命令行对象，绑定到导出命令实例
    cmd.parseArgs(args); // 解析命令行参数，填充导出命令的字段

    // Verify the deprecated value was parsed // 验证已弃用的值已被正确解析
    assertEquals(12, command.threadsDeprecated); // 断言threadsDeprecated字段值为12

    // Apply deprecated options (this is what the command does after validation) // 应用已弃用选项（这是命令在验证后执行的操作）
    command.applyDeprecatedOptions(); // 调用applyDeprecatedOptions方法，将已弃用选项的值应用到新字段

    // Verify the value was applied to maxThreads // 验证值已应用到maxThreads字段
    assertEquals(12, command.maxThreads); // 断言maxThreads字段值为12
  } // 结束测试方法

  @Test // 标记此方法为测试方法，验证使用新的max-threads选项时的值解析逻辑
  void call_withMaxThreadsSpecified_shouldUseSpecifiedValue() { // 测试方法：指定max-threads选项时应使用指定的值
    // Simulate command line parsing with --max-threads // 模拟使用--max-threads选项的命令行解析
    String[] args = { // 创建命令行参数数组
      "--config", // 配置文件选项前缀
      "scalardb.properties", // 配置文件路径
      "--namespace", // 命名空间选项前缀
      "scalar", // 命名空间名称
      "--table", // 表名选项前缀
      "asset", // 表名
      "--format", // 格式选项前缀
      "JSON", // 输出格式
      "--max-threads", // 新的max-threads选项前缀
      "8" // 线程数设置为8
    }; // 结束参数数组定义
    ExportCommand command = new ExportCommand(); // 创建新的导出命令实例
    CommandLine cmd = new CommandLine(command); // 创建Picocli命令行对象，绑定到导出命令实例
    cmd.parseArgs(args); // 解析命令行参数，填充导出命令的字段

    // Verify the value was parsed // 验证值已被正确解析
    assertEquals(8, command.maxThreads); // 断言maxThreads字段值为8
  } // 结束测试方法

  @Test // 标记此方法为测试方法，验证不指定max-threads时的默认值逻辑
  void call_withoutMaxThreads_shouldDefaultToAvailableProcessors() { // 测试方法：不指定max-threads时应默认为可用处理器数
    // Simulate command line parsing without --max-threads // 模拟不使用--max-threads选项的命令行解析
    String[] args = { // 创建命令行参数数组
      "--config", // 配置文件选项前缀
      "scalardb.properties", // 配置文件路径
      "--namespace", // 命名空间选项前缀
      "scalar", // 命名空间名称
      "--table", // 表名选项前缀
      "asset", // 表名
      "--format", // 格式选项前缀
      "JSON" // 输出格式
    }; // 结束参数数组定义
    ExportCommand command = new ExportCommand(); // 创建新的导出命令实例
    CommandLine cmd = new CommandLine(command); // 创建Picocli命令行对象，绑定到导出命令实例
    cmd.parseArgs(args); // 解析命令行参数，填充导出命令的字段

    // Verify maxThreads is null before validation // 验证验证前maxThreads为null
    assertEquals(null, command.maxThreads); // 断言maxThreads字段值为null

    // Simulate what happens in call() after validation // 模拟call()方法中验证后发生的操作
    command.spec = cmd.getCommandSpec(); // 设置命令规范对象
    command.applyDeprecatedOptions(); // 应用已弃用选项
    if (command.maxThreads == null) { // 如果maxThreads为null
      command.maxThreads = Runtime.getRuntime().availableProcessors(); // 将maxThreads设置为可用处理器数
    } // 结束if条件块

    // Verify it was set to available processors // 验证已设置为可用处理器数
    assertEquals(Runtime.getRuntime().availableProcessors(), command.maxThreads); // 断言maxThreads字段值等于可用处理器数
  } // 结束测试方法

  @Test // 标记此方法为测试方法，验证使用已弃用的include-metadata选项时的解析和检测逻辑
  void call_withDeprecatedIncludeMetadataOption_shouldParseAndDetectOption() { // 测试方法：使用已弃用的include-metadata选项时应能解析并检测该选项
    // Test that the deprecated option can be parsed without crashing // 测试已弃用选项可以解析而不会崩溃
    // and is detected for warning purposes (both long and short forms) // 并且能被检测以用于警告目的（包括长格式和短格式）
    String[] argsWithLongForm = { // 创建长格式选项的参数数组
      "--config", // 配置文件选项前缀
      "scalardb.properties", // 配置文件路径
      "--namespace", // 命名空间选项前缀
      "scalar", // 命名空间名称
      "--table", // 表名选项前缀
      "asset", // 表名
      "--format", // 格式选项前缀
      "JSON", // 输出格式
      "--include-metadata" // 已弃用的include-metadata长格式选项
    }; // 结束长格式参数数组定义

    String[] argsWithShortForm = { // 创建短格式选项的参数数组
      "--config", // 配置文件选项前缀
      "scalardb.properties", // 配置文件路径
      "--namespace", // 命名空间选项前缀
      "scalar", // 命名空间名称
      "--table", // 表名选项前缀
      "asset", // 表名
      "--format", // 格式选项前缀
      "JSON", // 输出格式
      "-m" // 已弃用的include-metadata短格式选项
    }; // 结束短格式参数数组定义

    // Test long form // 测试长格式选项
    ExportCommand commandLong = new ExportCommand(); // 创建新的导出命令实例用于长格式测试
    CommandLine cmdLong = new CommandLine(commandLong); // 创建Picocli命令行对象，绑定到导出命令实例
    cmdLong.parseArgs(argsWithLongForm); // 解析长格式命令行参数
    commandLong.spec = cmdLong.getCommandSpec(); // 设置命令规范对象

    // Verify the option is detected (so warning will trigger) // 验证选项被检测到（这样会触发警告）
    assertTrue( // 断言条件为true
        cmdLong // 获取命令行对象
            .getParseResult() // 获取解析结果
            .hasMatchedOption(ExportCommandOptions.DEPRECATED_INCLUDE_METADATA_OPTION)); // 检查是否匹配已弃用的include-metadata选项

    // Test short form // 测试短格式选项
    ExportCommand commandShort = new ExportCommand(); // 创建新的导出命令实例用于短格式测试
    CommandLine cmdShort = new CommandLine(commandShort); // 创建Picocli命令行对象，绑定到导出命令实例
    cmdShort.parseArgs(argsWithShortForm); // 解析短格式命令行参数
    commandShort.spec = cmdShort.getCommandSpec(); // 设置命令规范对象

    // Verify the short option is detected (so warning will trigger) // 验证短选项被检测到（这样会触发警告）
    assertTrue( // 断言条件为true
        cmdShort // 获取命令行对象
            .getParseResult() // 获取解析结果
            .hasMatchedOption(ExportCommandOptions.DEPRECATED_INCLUDE_METADATA_OPTION_SHORT)); // 检查是否匹配已弃用的include-metadata短格式选项
  } // 结束测试方法

  @Test // 标记此方法为测试方法，验证不使用已弃用的include-metadata选项时不应该检测到该选项
  void call_withoutDeprecatedIncludeMetadataOption_shouldNotDetectOption() { // 测试方法：不使用已弃用的include-metadata选项时不应检测到该选项
    // Verify that when the deprecated option is NOT used, it's not detected // 验证当未使用已弃用选项时，不会检测到它
    // (so warning won't trigger incorrectly) // （这样警告就不会错误地触发）
    String[] args = { // 创建命令行参数数组
      "--config", // 配置文件选项前缀
      "scalardb.properties", // 配置文件路径
      "--namespace", // 命名空间选项前缀
      "scalar", // 命名空间名称
      "--table", // 表名选项前缀
      "asset", // 表名
      "--format", // 格式选项前缀
      "JSON" // 输出格式
    }; // 结束参数数组定义

    ExportCommand command = new ExportCommand(); // 创建新的导出命令实例
    CommandLine cmd = new CommandLine(command); // 创建Picocli命令行对象，绑定到导出命令实例
    cmd.parseArgs(args); // 解析命令行参数
    command.spec = cmd.getCommandSpec(); // 设置命令规范对象

    // Verify the option is NOT detected (so warning won't trigger) // 验证选项未被检测到（这样警告就不会触发）
    assertFalse( // 断言条件为false
        cmd // 获取命令行对象
            .getParseResult() // 获取解析结果
            .hasMatchedOption(ExportCommandOptions.DEPRECATED_INCLUDE_METADATA_OPTION)); // 检查是否匹配已弃用的include-metadata选项
  } // 结束测试方法
} // 结束ExportCommandTest类