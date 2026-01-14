package com.scalar.db.dataloader.core.dataimport.log; // 包声明，指定该测试类所属的包路径，位于数据导入日志模块中

import static org.junit.jupiter.api.Assertions.assertEquals; // 静态导入JUnit的断言方法，用于验证期望值与实际值是否相等
import static org.junit.jupiter.api.Assertions.assertFalse; // 静态导入JUnit的断言方法，用于验证条件为假
import static org.junit.jupiter.api.Assertions.assertTrue; // 静态导入JUnit的断言方法，用于验证条件为真

import com.fasterxml.jackson.core.type.TypeReference; // 导入Jackson的类型引用类，用于反序列化泛型集合
import com.scalar.db.dataloader.core.DataLoaderObjectMapper; // 导入数据加载器专用的对象映射器，用于JSON序列化和反序列化
import com.scalar.db.dataloader.core.dataimport.datachunk.ImportDataChunkStatus; // 导入数据块状态类，表示导入数据块的执行状态信息
import com.scalar.db.dataloader.core.dataimport.log.writer.DefaultLogWriterFactory; // 导入默认的日志写入器工厂，用于创建日志写入器实例
import com.scalar.db.dataloader.core.dataimport.log.writer.LogWriterFactory; // 导入日志写入器工厂接口，定义创建日志写入器的能力
import com.scalar.db.dataloader.core.dataimport.task.result.ImportTaskResult; // 导入导入任务结果类，包含单个导入任务的执行结果信息
import com.scalar.db.dataloader.core.dataimport.transactionbatch.ImportTransactionBatchResult; // 导入事务批次结果类，包含一个事务批次的执行结果信息
import java.io.IOException; // 导入IO异常类，处理文件读写过程中可能出现的异常
import java.nio.charset.StandardCharsets; // 导入标准字符集类，指定UTF-8字符编码格式
import java.nio.file.Files; // 导入文件工具类，提供文件操作方法
import java.nio.file.Path; // 导入路径类，表示文件系统中的路径
import java.time.Instant; // 导入瞬时时间类，表示时间轴上的一个瞬时点
import java.util.ArrayList; // 导入数组列表类，提供动态数组的实现
import java.util.Collections; // 导入集合工具类，提供集合操作的工具方法
import java.util.List; // 导入列表接口，定义有序集合的行为
import java.util.stream.Collectors; // 导入收集器类，提供流操作的收集方法
import java.util.stream.IntStream; // 导入整数流类，提供整数范围的操作
import org.junit.jupiter.api.BeforeEach; // 导入JUnit的BeforeEach注解，标记在每个测试方法执行前运行的初始化方法
import org.junit.jupiter.api.Test; // 导入JUnit的Test注解，标记测试方法
import org.junit.jupiter.api.io.TempDir; // 导入JUnit的TempDir注解，用于创建临时目录

class SplitByDataChunkImportLoggerTest { // 测试类声明，用于测试按数据块分割的导入日志记录器的功能

  private static final DataLoaderObjectMapper OBJECT_MAPPER = new DataLoaderObjectMapper(); // 静态常量，创建数据加载器对象映射器实例，用于测试中的JSON序列化和反序列化操作

  @TempDir Path tempDir; // 临时目录路径，JUnit自动创建并在测试后清理，用于存储测试生成的日志文件

  private LogWriterFactory logWriterFactory; // 日志写入器工厂实例，用于创建不同类型的日志写入器

  @BeforeEach // JUnit注解，标记在每个测试方法执行前运行的初始化方法
  void setUp() { // 测试前的初始化方法，准备测试所需的环境和对象
    ImportLoggerConfig importLoggerConfig = // 创建导入日志配置对象
        ImportLoggerConfig.builder() // 使用构建器模式创建配置对象
            .prettyPrint(false) // 设置不进行格式化输出，减少日志文件大小
            .isLogSuccessRecordsEnabled(false) // 禁用成功记录的日志功能
            .isLogRawSourceRecordsEnabled(false) // 禁用原始源记录的日志功能
            .logDirectoryPath("path") // 设置日志目录路径（测试中会被覆盖）
            .build(); // 构建配置对象
    logWriterFactory = new DefaultLogWriterFactory(importLoggerConfig); // 创建默认日志写入器工厂实例，传入配置对象
  }

  @Test // JUnit注解，标记该方法是测试方法
  void onTransactionBatchCompleted_NoErrors_ShouldWriteToDataChunkSuccessFiles() // 测试方法：验证当事务批次完成且无错误时，应该将结果写入数据块成功日志文件
      throws IOException { // 声明可能抛出IO异常
    testTransactionBatchCompleted(true, true); // 调用通用测试方法，参数表示成功且启用成功记录日志
  }

  @Test // JUnit注解，标记该方法是测试方法
  void onTransactionBatchCompleted_HasErrors_ShouldWriteToDataChunkFailureFiles() // 测试方法：验证当事务批次完成且有错误时，应该将结果写入数据块失败日志文件
      throws IOException { // 声明可能抛出IO异常
    testTransactionBatchCompleted(false, true); // 调用通用测试方法，参数表示失败且启用成功记录日志
  }

  @Test // JUnit注解，标记该方法是测试方法
  void onTransactionBatchCompleted_NoErrorsAndNoSuccessFileLogging_ShouldNotWriteToSuccessFiles() // 测试方法：验证当事务批次完成无错误但禁用成功文件日志时，不应该写入成功日志文件
      throws IOException { // 声明可能抛出IO异常
    testTransactionBatchCompleted(true, false); // 调用通用测试方法，参数表示成功但禁用成功记录日志
  }

  private void testTransactionBatchCompleted(boolean success, boolean logSuccessRecords) // 私有测试方法：测试事务批次完成的通用逻辑，参数success表示是否成功，logSuccessRecords表示是否启用成功记录日志
      throws IOException { // 声明可能抛出IO异常
    // Arrange // 准备阶段：设置测试数据和对象
    ImportLoggerConfig config = // 创建导入日志配置对象
        ImportLoggerConfig.builder() // 使用构建器模式创建配置对象
            .logDirectoryPath(tempDir.toString() + "/") // 设置日志目录路径为临时目录
            .isLogRawSourceRecordsEnabled(true) // 启用原始源记录的日志功能
            .isLogSuccessRecordsEnabled(logSuccessRecords) // 根据参数设置是否启用成功记录的日志功能
            .build(); // 构建配置对象
    SplitByDataChunkImportLogger importLogger = // 创建按数据块分割的导入日志记录器实例
        new SplitByDataChunkImportLogger(config, logWriterFactory); // 传入配置对象和日志写入器工厂

    List<ImportTransactionBatchResult> batchResults = new ArrayList<>(); // 创建事务批次结果列表，用于存储测试数据

    for (int i = 1; i <= 3; i++) { // 循环创建3个事务批次结果
      List<ImportTaskResult> records = // 创建导入任务结果列表
          Collections.singletonList( // 创建包含单个元素的不可变列表
              ImportTaskResult.builder() // 使用构建器模式创建导入任务结果对象
                  .rowNumber(i) // 设置行号为循环变量i
                  .targets(Collections.EMPTY_LIST) // 设置目标列表为空列表
                  .rawRecord(OBJECT_MAPPER.createObjectNode()) // 设置原始记录为空的JSON对象节点
                  .build()); // 构建导入任务结果对象
      ImportTransactionBatchResult result = // 创建事务批次结果对象
          ImportTransactionBatchResult.builder() // 使用构建器模式创建事务批次结果对象
              .dataChunkId(i) // 设置数据块ID为循环变量i
              .transactionBatchId(1) // 设置事务批次ID为1
              .records(records) // 设置记录列表
              .success(success) // 设置成功状态为传入的success参数
              .build(); // 构建事务批次结果对象
      batchResults.add(result); // 将批次结果添加到列表中
    }

    // Act // 执行阶段：调用被测试的方法
    for (ImportTransactionBatchResult batchResult : batchResults) { // 遍历所有批次结果
      importLogger.onTransactionBatchCompleted(batchResult); // 调用日志记录器的事务批次完成方法
      importLogger.onDataChunkCompleted( // 调用日志记录器的数据块完成方法
          ImportDataChunkStatus.builder().dataChunkId(batchResult.getDataChunkId()).build()); // 创建数据块状态对象并传入数据块ID
    }
    importLogger.onAllDataChunksCompleted(); // 调用日志记录器的所有数据块完成方法，触发日志文件的最终写入

    // Assert // 断言阶段：验证执行结果是否符合预期
    for (int i = 0; i < batchResults.size(); i++) { // 遍历所有批次结果
      ImportTransactionBatchResult batchResult = batchResults.get(i); // 获取当前批次结果
      String logFileNameFormat = // 根据成功状态确定日志文件名格式
          success // 判断是否成功
              ? SplitByDataChunkImportLogger.SUCCESS_LOG_FILE_NAME_FORMAT // 成功时使用成功日志文件名格式
              : SplitByDataChunkImportLogger.FAILURE_LOG_FILE_NAME_FORMAT; // 失败时使用失败日志文件名格式
      Path dataChunkLogFileName = tempDir.resolve(String.format(logFileNameFormat, i + 1)); // 解析数据块日志文件的完整路径

      if (success && logSuccessRecords) { // 如果成功且启用了成功记录日志
        assertTrue(Files.exists(dataChunkLogFileName), "Data chunk success log file should exist"); // 断言数据块成功日志文件应该存在
        assertTransactionBatchResult(batchResult, dataChunkLogFileName); // 调用断言方法验证日志文件内容
      } else if (!success) { // 如果失败
        assertTrue(Files.exists(dataChunkLogFileName), "Data chunk failure log file should exist"); // 断言数据块失败日志文件应该存在
        assertTransactionBatchResult(batchResult, dataChunkLogFileName); // 调用断言方法验证日志文件内容
      } else { // 如果成功但未启用成功记录日志
        assertFalse( // 断言数据块成功日志文件不应该存在
            Files.exists(dataChunkLogFileName), "Data chunk success log file should not exist"); // 验证文件不存在
      }
    }
  }

  private void assertTransactionBatchResult( // 私有断言方法：验证事务批次结果是否与日志文件内容一致
      ImportTransactionBatchResult expected, Path dataChunkLogFileName) throws IOException { // 参数：期望的事务批次结果和日志文件路径，声明可能抛出IO异常
    //    String logContent = Files.readString(dataChunkLogFileName); // 注释掉的代码：使用Files.readString读取文件内容（可能不兼容旧版本Java）
    String logContent = // 读取日志文件内容
        new String(Files.readAllBytes(dataChunkLogFileName), StandardCharsets.UTF_8); // 使用Files.readAllBytes读取所有字节并转换为UTF-8字符串
    DataLoaderObjectMapper objectMapper = new DataLoaderObjectMapper(); // 创建数据加载器对象映射器实例
    List<ImportTransactionBatchResult> logEntries = // 从日志内容反序列化为事务批次结果列表
        objectMapper.readValue( // 调用对象映射器的读取方法
            logContent, new TypeReference<List<ImportTransactionBatchResult>>() {}); // 传入日志内容和类型引用，指定反序列化的目标类型
    ImportTransactionBatchResult actual = logEntries.get(0); // 获取日志条目列表中的第一个元素作为实际结果

    assertEquals(expected.getDataChunkId(), actual.getDataChunkId(), "Data chunk ID should match"); // 断言数据块ID应该匹配
    assertEquals( // 断言事务批次ID应该匹配
        expected.getTransactionBatchId(), // 期望的事务批次ID
        actual.getTransactionBatchId(), // 实际的事务批次ID
        "Transaction batch ID should match"); // 断言失败时的错误消息
    assertEquals( // 断言事务ID应该匹配
        expected.getTransactionId(), // 期望的事务ID
        actual.getTransactionId(), // 实际的事务ID
        "Transaction ID should match"); // 断言失败时的错误消息
    assertEquals(expected.isSuccess(), actual.isSuccess(), "Success status should match"); // 断言成功状态应该匹配

    List<ImportTaskResult> expectedRecords = expected.getRecords(); // 获取期望的记录列表
    List<ImportTaskResult> actualRecords = actual.getRecords(); // 获取实际的记录列表
    assertEquals(expectedRecords.size(), actualRecords.size(), "Number of records should match"); // 断言记录数量应该匹配
    for (int j = 0; j < expectedRecords.size(); j++) { // 遍历所有记录
      ImportTaskResult expectedRecord = expectedRecords.get(j); // 获取期望的记录
      ImportTaskResult actualRecord = actualRecords.get(j); // 获取实际的记录
      assertEquals( // 断言行号应该匹配
          expectedRecord.getRowNumber(), // 期望的行号
          actualRecord.getRowNumber(), // 实际的行号
          "Row number should match"); // 断言失败时的错误消息
      assertEquals( // 断言原始记录应该匹配
          expectedRecord.getRawRecord(), // 期望的原始记录
          actualRecord.getRawRecord(), // 实际的原始记录
          "Raw record should match"); // 断言失败时的错误消息
      assertEquals( // 断言目标列表应该匹配
          expectedRecord.getTargets(), // 期望的目标列表
          actualRecord.getTargets(), // 实际的目标列表
          "Targets should match"); // 断言失败时的错误消息
    }
  }

  @Test // JUnit注解，标记该方法是测试方法
  void onDataChunkCompleted_NoErrors_ShouldWriteToSummaryLogFile() throws IOException { // 测试方法：验证当数据块完成且无错误时，应该将状态写入汇总日志文件
    testDataChunkCompleted( // 调用通用测试方法
        String.format(SplitByDataChunkImportLogger.SUMMARY_LOG_FILE_NAME_FORMAT, "%d"), false); // 传入汇总日志文件名格式和hasErrors=false参数
  }

  @Test // JUnit注解，标记该方法是测试方法
  void onDataChunkCompleted_HasErrors_ShouldWriteToSummaryLogFile() throws IOException { // 测试方法：验证当数据块完成且有错误时，应该将状态写入汇总日志文件
    testDataChunkCompleted( // 调用通用测试方法
        String.format(SplitByDataChunkImportLogger.SUMMARY_LOG_FILE_NAME_FORMAT, "%d"), true); // 传入汇总日志文件名格式和hasErrors=true参数
  }

  private void testDataChunkCompleted(String logFilePattern, boolean hasErrors) throws IOException { // 私有测试方法：测试数据块完成的通用逻辑，参数logFilePattern表示日志文件名格式，hasErrors表示是否有错误
    ImportLoggerConfig config = // 创建导入日志配置对象
        ImportLoggerConfig.builder() // 使用构建器模式创建配置对象
            .logDirectoryPath(tempDir.toString() + "/") // 设置日志目录路径为临时目录
            .isLogRawSourceRecordsEnabled(true) // 启用原始源记录的日志功能
            .isLogSuccessRecordsEnabled(true) // 启用成功记录的日志功能
            .build(); // 构建配置对象
    SplitByDataChunkImportLogger importLogger = // 创建按数据块分割的导入日志记录器实例
        new SplitByDataChunkImportLogger(config, logWriterFactory); // 传入配置对象和日志写入器工厂

    List<ImportDataChunkStatus> dataChunkStatuses = // 创建数据块状态列表
        IntStream.rangeClosed(1, 2) // 创建从1到2的整数流
            .mapToObj(id -> createDataChunkStatus(id, hasErrors)) // 将每个整数映射为数据块状态对象
            .collect(Collectors.toList()); // 收集流结果为列表

    dataChunkStatuses.forEach(importLogger::onDataChunkCompleted); // 遍历所有数据块状态并调用日志记录器的数据块完成方法
    importLogger.onAllDataChunksCompleted(); // 调用日志记录器的所有数据块完成方法，触发日志文件的最终写入

    assertDataChunkStatusLog(logFilePattern, dataChunkStatuses); // 调用断言方法验证数据块状态日志
  }

  private ImportDataChunkStatus createDataChunkStatus(int dataChunkId, boolean hasErrors) { // 私有辅助方法：创建数据块状态对象，参数dataChunkId表示数据块ID，hasErrors表示是否有错误
    return ImportDataChunkStatus.builder() // 返回构建的数据块状态对象
        .dataChunkId(dataChunkId) // 设置数据块ID
        .startTime(Instant.now()) // 设置开始时间为当前时间
        .endTime(Instant.now()) // 设置结束时间为当前时间
        .totalRecords(100) // 设置总记录数为100
        .successCount(hasErrors ? 90 : 100) // 根据hasErrors参数设置成功计数（有错误时为90，无错误时为100）
        .failureCount(hasErrors ? 10 : 0) // 根据hasErrors参数设置失败计数（有错误时为10，无错误时为0）
        .batchCount(5) // 设置批次数为5
        .totalDurationInMilliSeconds(1000) // 设置总持续时间为1000毫秒
        .build(); // 构建数据块状态对象
  }

  private void assertDataChunkStatusLog( // 私有断言方法：验证数据块状态日志是否与预期一致
      String logFilePattern, List<ImportDataChunkStatus> dataChunkStatuses) throws IOException { // 参数：日志文件名格式和数据块状态列表，声明可能抛出IO异常
    for (ImportDataChunkStatus dataChunkStatus : dataChunkStatuses) { // 遍历所有数据块状态
      String logFileName = String.format(logFilePattern, dataChunkStatus.getDataChunkId()); // 根据数据块ID格式化日志文件名
      Path dataChunkLogFile = tempDir.resolve(logFileName); // 解析数据块日志文件的完整路径
      assertTrue(Files.exists(dataChunkLogFile), "Data chunk summary log file should exist"); // 断言数据块汇总日志文件应该存在

      //      String logContent = Files.readString(dataChunkLogFile); // 注释掉的代码：使用Files.readString读取文件内容（可能不兼容旧版本Java）
      String logContent = // 读取日志文件内容
          new String(Files.readAllBytes(dataChunkLogFile), StandardCharsets.UTF_8); // 使用Files.readAllBytes读取所有字节并转换为UTF-8字符串
      DataLoaderObjectMapper objectMapper = new DataLoaderObjectMapper(); // 创建数据加载器对象映射器实例
      List<ImportDataChunkStatus> logEntries = // 从日志内容反序列化为数据块状态列表
          objectMapper.readValue( // 调用对象映射器的读取方法
              logContent, new TypeReference<List<ImportDataChunkStatus>>() {}); // 传入日志内容和类型引用，指定反序列化的目标类型

      assertEquals(1, logEntries.size()); // 断言日志条目数量应该为1
      assertDataChunkStatusEquals(dataChunkStatus, logEntries.get(0)); // 调用断言方法验证数据块状态是否相等
    }
  }

  private void assertDataChunkStatusEquals( // 私有断言方法：验证两个数据块状态对象是否相等
      ImportDataChunkStatus expected, ImportDataChunkStatus actual) { // 参数：期望的数据块状态和实际的数据块状态
    assertEquals(expected.getDataChunkId(), actual.getDataChunkId()); // 断言数据块ID应该相等
    assertEquals(expected.getStartTime(), actual.getStartTime()); // 断言开始时间应该相等
    assertEquals(expected.getEndTime(), actual.getEndTime()); // 断言结束时间应该相等
    assertEquals(expected.getTotalRecords(), actual.getTotalRecords()); // 断言总记录数应该相等
    assertEquals(expected.getSuccessCount(), actual.getSuccessCount()); // 断言成功计数应该相等
    assertEquals(expected.getFailureCount(), actual.getFailureCount()); // 断言失败计数应该相等
    assertEquals(expected.getBatchCount(), actual.getBatchCount()); // 断言批次数应该相等
    assertEquals( // 断言总持续时间（毫秒）应该相等
        expected.getTotalDurationInMilliSeconds(), // 期望的总持续时间
        actual.getTotalDurationInMilliSeconds()); // 实际的总持续时间
  }
} // 类结束右大括号