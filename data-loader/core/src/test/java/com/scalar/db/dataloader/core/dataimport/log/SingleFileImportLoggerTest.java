package com.scalar.db.dataloader.core.dataimport.log; // 包声明，定义测试类所属的包路径

import static org.junit.jupiter.api.Assertions.assertEquals; // 导入JUnit 5的静态断言方法assertEquals，用于验证相等性
import static org.junit.jupiter.api.Assertions.assertFalse; // 导入JUnit 5的静态断言方法assertFalse，用于验证false条件
import static org.junit.jupiter.api.Assertions.assertNull; // 导入JUnit 5的静态断言方法assertNull，用于验证null值
import static org.junit.jupiter.api.Assertions.assertTrue; // 导入JUnit 5的静态断言方法assertTrue，用于验证true条件

import com.fasterxml.jackson.core.type.TypeReference; // 导入Jackson的TypeReference类，用于处理泛型类型的JSON反序列化
import com.scalar.db.dataloader.core.DataLoaderObjectMapper; // 导入DataLoader的ObjectMapper封装类，用于JSON序列化和反序列化
import com.scalar.db.dataloader.core.dataimport.datachunk.ImportDataChunkStatus; // 导入导入数据块状态类，表示数据块的处理状态
import com.scalar.db.dataloader.core.dataimport.log.writer.DefaultLogWriterFactory; // 导入默认的日志写入器工厂类，用于创建日志写入器实例
import com.scalar.db.dataloader.core.dataimport.log.writer.LogWriterFactory; // 导入日志写入器工厂接口，定义创建日志写入器的契约
import com.scalar.db.dataloader.core.dataimport.task.result.ImportTaskResult; // 导入导入任务结果类，表示单个导入任务的处理结果
import com.scalar.db.dataloader.core.dataimport.transactionbatch.ImportTransactionBatchResult; // 导入导入事务批次结果类，表示事务批次的处理结果
import java.io.IOException; // 导入Java IO异常类，用于处理输入输出操作异常
import java.nio.charset.StandardCharsets; // 导入标准字符集类，用于指定字符编码为UTF-8
import java.nio.file.Files; // 导入Java NIO文件工具类，用于文件操作
import java.nio.file.Path; // 导入Java NIO路径类，用于表示文件系统路径
import java.time.Instant; // 导入Java时间类，用于表示时间戳
import java.util.ArrayList; // 导入Java动态数组类，用于存储可变长度的对象列表
import java.util.Collections; // 导入Java集合工具类，提供不可修改集合等静态方法
import java.util.List; // 导入Java列表接口，定义有序集合的行为
import java.util.stream.Collectors; // 导入Java流收集器工具类，用于流的聚合操作
import java.util.stream.Stream; // 导入Java流接口，用于函数式编程风格的集合处理
import org.junit.jupiter.api.AfterEach; // 导入JUnit 5的AfterEach注解，标记在每个测试方法之后执行的方法
import org.junit.jupiter.api.BeforeEach; // 导入JUnit 5的BeforeEach注解，标记在每个测试方法之前执行的方法
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，标记测试方法
import org.junit.jupiter.api.io.TempDir; // 导入JUnit 5的TempDir注解，用于创建和管理临时目录
import org.slf4j.Logger; // 导入SLF4J日志接口，提供日志记录功能
import org.slf4j.LoggerFactory; // 导入SLF4J日志工厂类，用于创建Logger实例

class SingleFileImportLoggerTest { // 测试类声明，用于测试SingleFileImportLogger类的功能

  private static final Logger logger = LoggerFactory.getLogger(SingleFileImportLoggerTest.class); // 静态日志记录器，用于记录测试过程中的日志信息
  private static final DataLoaderObjectMapper OBJECT_MAPPER = new DataLoaderObjectMapper(); // 静态ObjectMapper实例，用于JSON数据的序列化和反序列化

  @TempDir Path tempDir; // 临时目录路径，由JUnit 5自动创建和管理，用于存储测试过程中的临时文件

  private LogWriterFactory logWriterFactory; // 日志写入器工厂实例，用于创建日志写入器

  @BeforeEach // 前置处理注解，在每个测试方法执行前调用
  void setUp() { // 测试前置设置方法，初始化测试所需的对象
    ImportLoggerConfig importLoggerConfig = // 创建导入日志配置对象，配置日志相关参数
        ImportLoggerConfig.builder() // 使用建造者模式开始构建配置
            .prettyPrint(false) // 设置不使用美化打印，日志文件不格式化
            .isLogSuccessRecordsEnabled(false) // 设置不记录成功记录到日志
            .isLogRawSourceRecordsEnabled(false) // 设置不记录原始源记录到日志
            .logDirectoryPath("path") // 设置日志目录路径为测试路径
            .build(); // 完成配置对象的构建
    logWriterFactory = new DefaultLogWriterFactory(importLoggerConfig); // 创建默认日志写入器工厂实例，传入配置对象
  }

  @AfterEach // 后置处理注解，在每个测试方法执行后调用
  void tearDown() throws IOException { // 测试后置清理方法，清理测试过程中创建的临时文件
    cleanUpTempDir(); // 调用清理临时目录的方法
  }

  private void cleanUpTempDir() throws IOException { // 清理临时目录的方法，删除所有临时文件
    try (Stream<Path> paths = Files.list(tempDir)) { // 使用try-with-resources列出临时目录下的所有文件
      paths.forEach(this::deleteFile); // 遍历每个文件并调用删除方法
    } // 自动关闭文件流，释放资源
  }

  private void deleteFile(Path file) { // 删除单个文件的方法
    try { // 尝试执行删除操作
      Files.deleteIfExists(file); // 如果文件存在则删除，不存在则忽略
    } catch (IOException e) { // 捕获IO异常
      logger.error("Failed to delete file: {}", file, e); // 记录删除失败的错误日志，包含文件路径和异常信息
    } // 异常处理结束
  }

  @Test // 测试方法注解，标记为单元测试
  void onTransactionBatchCompleted_NoErrors_ShouldWriteToSuccessLogFile() throws IOException { // 测试方法：验证事务批次完成且无错误时，应写入成功日志文件
    testTransactionBatchCompleted(true, true); // 调用通用测试方法，传入success=true和logSuccessRecords=true
  }

  @Test // 测试方法注解，标记为单元测试
  void onTransactionBatchCompleted_HasErrors_ShouldWriteToFailureLogFile() throws IOException { // 测试方法：验证事务批次完成且有错误时，应写入失败日志文件
    testTransactionBatchCompleted(false, true); // 调用通用测试方法，传入success=false和logSuccessRecords=true
  }

  private void testTransactionBatchCompleted(boolean success, boolean logSuccessRecords) // 通用测试方法，测试事务批次完成的日志记录功能
      throws IOException { // 声明可能抛出IO异常
    // Arrange // 测试准备阶段
    ImportLoggerConfig config = // 创建导入日志配置对象
        ImportLoggerConfig.builder() // 使用建造者模式开始构建配置
            .logDirectoryPath(tempDir.toString() + "/") // 设置日志目录路径为临时目录
            .isLogRawSourceRecordsEnabled(true) // 启用原始源记录的日志记录
            .isLogSuccessRecordsEnabled(logSuccessRecords) // 根据参数设置是否记录成功记录
            .build(); // 完成配置对象的构建
    SingleFileImportLogger importLogger = new SingleFileImportLogger(config, logWriterFactory); // 创建单文件导入日志记录器实例

    List<ImportTransactionBatchResult> batchResults = createBatchResults(1, success); // 创建测试用的事务批次结果列表

    // Act // 测试执行阶段
    for (ImportTransactionBatchResult batchResult : batchResults) { // 遍历每个批次结果
      importLogger.onTransactionBatchCompleted(batchResult); // 调用日志记录器记录批次完成事件
      importLogger.onDataChunkCompleted( // 调用日志记录器记录数据块完成事件
          ImportDataChunkStatus.builder().dataChunkId(batchResult.getDataChunkId()).build()); // 创建数据块状态对象并传入数据块ID
    } // 循环结束
    importLogger.onAllDataChunksCompleted(); // 调用日志记录器记录所有数据块完成事件

    // Assert // 测试断言阶段
    assertTransactionBatchResults(batchResults, success, logSuccessRecords); // 验证事务批次结果是否正确写入日志文件
  }

  private List<ImportTransactionBatchResult> createBatchResults(int count, boolean success) { // 创建测试用的事务批次结果列表
    List<ImportTransactionBatchResult> batchResults = new ArrayList<>(); // 创建空的批次结果列表

    for (int i = 1; i <= count; i++) { // 循环创建指定数量的批次结果
      List<ImportTaskResult> records = // 创建导入任务结果列表
          Collections.singletonList( // 创建包含单个元素的不可变列表
              ImportTaskResult.builder() // 使用建造者模式开始构建任务结果
                  .rowNumber(i) // 设置行号为当前循环索引
                  .rawRecord(OBJECT_MAPPER.createObjectNode()) // 设置原始记录为空的JSON对象
                  .targets(Collections.EMPTY_LIST) // 设置目标列表为空列表
                  .build()); // 完成任务结果的构建
      ImportTransactionBatchResult result = // 创建事务批次结果对象
          ImportTransactionBatchResult.builder() // 使用建造者模式开始构建批次结果
              .dataChunkId(i) // 设置数据块ID为当前循环索引
              .transactionBatchId(1) // 设置事务批次ID为1
              .records(records) // 设置记录列表
              .success(success) // 设置成功状态为传入的参数
              .build(); // 完成批次结果的构建
      batchResults.add(result); // 将批次结果添加到列表中
    } // 循环结束

    return batchResults; // 返回批次结果列表
  }

  private void assertTransactionBatchResults( // 断言事务批次结果的方法，验证日志文件内容是否正确
      List<ImportTransactionBatchResult> batchResults, boolean success, boolean logSuccessRecords) // 参数：批次结果列表、成功状态、是否记录成功记录
      throws IOException { // 声明可能抛出IO异常
    DataLoaderObjectMapper objectMapper = new DataLoaderObjectMapper(); // 创建ObjectMapper实例用于JSON解析

    // Single file log mode // 单文件日志模式
    Path logFileName = // 构建日志文件路径
        tempDir.resolve( // 解析相对路径为绝对路径
            success // 根据成功状态选择日志文件名
                ? SingleFileImportLogger.SUCCESS_LOG_FILE_NAME // 成功时使用成功日志文件名
                : SingleFileImportLogger.FAILURE_LOG_FILE_NAME); // 失败时使用失败日志文件名
    if (logSuccessRecords || !success) { // 如果启用了成功记录或记录失败结果
      assertTrue(Files.exists(logFileName), "Log file should exist"); // 断言日志文件存在

      String logContent = new String(Files.readAllBytes(logFileName), StandardCharsets.UTF_8); // 读取日志文件内容为UTF-8字符串

      List<ImportTransactionBatchResult> logEntries = // 将日志内容反序列化为批次结果列表
          objectMapper.readValue( // 使用ObjectMapper解析JSON
              logContent, new TypeReference<List<ImportTransactionBatchResult>>() {}); // 使用TypeReference指定泛型类型

      assertEquals( // 断言日志条目数量与批次结果数量一致
          batchResults.size(), // 期望的批次结果数量
          logEntries.size(), // 实际的日志条目数量
          "Number of log entries should match the number of batch results"); // 断言失败时的错误消息

      for (int i = 0; i < batchResults.size(); i++) { // 遍历每个批次结果
        assertTransactionBatchResult(batchResults.get(i), logEntries.get(i)); // 逐个断言批次结果与日志条目相等
      } // 循环结束
    } else { // 如果不记录成功记录且记录成功结果
      assertFalse(Files.exists(logFileName), "Log file should not exist"); // 断言日志文件不存在
    } // 条件判断结束
  }

  @Test // 测试方法注解，标记为单元测试
  void onTransactionBatchCompleted_HasErrors_ShouldWriteToFailureLogFileWithoutRawRecord() // 测试方法：验证事务批次完成且有错误且不记录原始记录时，应写入失败日志文件
      throws IOException { // 声明可能抛出IO异常
    testTransactionBatchCompletedForRawRecords(false); // 调用测试方法，传入logRawRecords=false
  }

  @Test // 测试方法注解，标记为单元测试
  void onTransactionBatchCompleted_HasErrors_ShouldWriteToFailureLogFileWithRawRecord() // 测试方法：验证事务批次完成且有错误且记录原始记录时，应写入失败日志文件
      throws IOException { // 声明可能抛出IO异常
    testTransactionBatchCompletedForRawRecords(true); // 调用测试方法，传入logRawRecords=true
  }

  private void testTransactionBatchCompletedForRawRecords(boolean logRawRecords) // 测试原始记录日志记录功能的通用方法
      throws IOException { // 声明可能抛出IO异常
    // Arrange // 测试准备阶段
    ImportLoggerConfig config = // 创建导入日志配置对象
        ImportLoggerConfig.builder() // 使用建造者模式开始构建配置
            .logDirectoryPath(tempDir.toString() + "/") // 设置日志目录路径为临时目录
            .isLogRawSourceRecordsEnabled(logRawRecords) // 根据参数设置是否记录原始源记录
            .isLogSuccessRecordsEnabled(false) // 禁用成功记录的日志记录
            .build(); // 完成配置对象的构建
    SingleFileImportLogger importLogger = new SingleFileImportLogger(config, logWriterFactory); // 创建单文件导入日志记录器实例

    List<ImportTransactionBatchResult> batchResults = createBatchResults(1, false); // 创建包含失败结果的批次结果列表

    // Act // 测试执行阶段
    for (ImportTransactionBatchResult batchResult : batchResults) { // 遍历每个批次结果
      importLogger.onTransactionBatchCompleted(batchResult); // 调用日志记录器记录批次完成事件
      importLogger.onDataChunkCompleted( // 调用日志记录器记录数据块完成事件
          ImportDataChunkStatus.builder().dataChunkId(batchResult.getDataChunkId()).build()); // 创建数据块状态对象并传入数据块ID
    } // 循环结束
    importLogger.onAllDataChunksCompleted(); // 调用日志记录器记录所有数据块完成事件

    // Assert // 测试断言阶段
    assertTransactionBatchResultsForRawRecords(logRawRecords); // 验证原始记录是否正确记录到日志文件
  }

  private void assertTransactionBatchResultsForRawRecords(boolean logRawRecord) throws IOException { // 断言原始记录日志记录功能的方法
    DataLoaderObjectMapper objectMapper = new DataLoaderObjectMapper(); // 创建ObjectMapper实例用于JSON解析

    Path logFileName = tempDir.resolve(SingleFileImportLogger.FAILURE_LOG_FILE_NAME); // 构建失败日志文件路径
    assertTrue(Files.exists(logFileName), "Log file should exist"); // 断言日志文件存在
    String logContent = new String(Files.readAllBytes(logFileName), StandardCharsets.UTF_8); // 读取日志文件内容为UTF-8字符串
    List<ImportTransactionBatchResult> logEntries = // 将日志内容反序列化为批次结果列表
        objectMapper.readValue( // 使用ObjectMapper解析JSON
            logContent, new TypeReference<List<ImportTransactionBatchResult>>() {}); // 使用TypeReference指定泛型类型
    ImportTaskResult importTaskResult = logEntries.get(0).getRecords().get(0); // 获取第一个批次结果的第一个任务结果
    if (logRawRecord) { // 如果启用了原始记录日志
      assertEquals(OBJECT_MAPPER.createObjectNode(), importTaskResult.getRawRecord()); // 断言原始记录为空的JSON对象
    } else { // 如果未启用原始记录日志
      assertNull(importTaskResult.getRawRecord()); // 断言原始记录为null
    } // 条件判断结束
  }

  private void assertTransactionBatchResult( // 断言单个事务批次结果的方法
      ImportTransactionBatchResult expected, ImportTransactionBatchResult actual) { // 参数：期望的批次结果和实际的批次结果
    assertEquals(expected.getDataChunkId(), actual.getDataChunkId(), "Data chunk ID should match"); // 断言数据块ID匹配
    assertEquals( // 断言事务批次ID匹配
        expected.getTransactionBatchId(), // 期望的事务批次ID
        actual.getTransactionBatchId(), // 实际的事务批次ID
        "Transaction batch ID should match"); // 断言失败时的错误消息
    assertEquals( // 断言事务ID匹配
        expected.getTransactionId(), // 期望的事务ID
        actual.getTransactionId(), // 实际的事务ID
        "Transaction ID should match"); // 断言失败时的错误消息
    assertEquals(expected.isSuccess(), actual.isSuccess(), "Success status should match"); // 断言成功状态匹配

    List<ImportTaskResult> expectedRecords = expected.getRecords(); // 获取期望的记录列表
    List<ImportTaskResult> actualRecords = actual.getRecords(); // 获取实际的记录列表
    assertEquals(expectedRecords.size(), actualRecords.size(), "Number of records should match"); // 断言记录数量匹配
    for (int j = 0; j < expectedRecords.size(); j++) { // 遍历每条记录
      ImportTaskResult expectedRecord = expectedRecords.get(j); // 获取期望的记录
      ImportTaskResult actualRecord = actualRecords.get(j); // 获取实际的记录
      assertEquals( // 断言行号匹配
          expectedRecord.getRowNumber(), // 期望的行号
          actualRecord.getRowNumber(), // 实际的行号
          "Row number should match"); // 断言失败时的错误消息
      assertEquals( // 断言原始记录匹配
          expectedRecord.getRawRecord(), // 期望的原始记录
          actualRecord.getRawRecord(), // 实际的原始记录
          "Raw record should match"); // 断言失败时的错误消息
      assertEquals( // 断言目标列表匹配
          expectedRecord.getTargets(), // 期望的目标列表
          actualRecord.getTargets(), // 实际的目标列表
          "Targets should match"); // 断言失败时的错误消息
    } // 循环结束
  }

  @Test // 测试方法注解，标记为单元测试
  void onDataChunkCompleted_NoErrors_ShouldWriteToSummaryLogFile() throws IOException { // 测试方法：验证数据块完成且无错误时，应写入汇总日志文件
    testDataChunkCompleted(false); // 调用通用测试方法，传入hasErrors=false
  }

  @Test // 测试方法注解，标记为单元测试
  void onDataChunkCompleted_HasErrors_ShouldWriteToSummaryLogFile() throws IOException { // 测试方法：验证数据块完成且有错误时，应写入汇总日志文件
    testDataChunkCompleted(true); // 调用通用测试方法，传入hasErrors=true
  }

  private void testDataChunkCompleted(boolean hasErrors) throws IOException { // 通用测试方法，测试数据块完成的日志记录功能
    ImportLoggerConfig config = // 创建导入日志配置对象
        ImportLoggerConfig.builder() // 使用建造者模式开始构建配置
            .logDirectoryPath(tempDir.toString() + "/") // 设置日志目录路径为临时目录
            .isLogRawSourceRecordsEnabled(true) // 启用原始源记录的日志记录
            .isLogSuccessRecordsEnabled(true) // 启用成功记录的日志记录
            .build(); // 完成配置对象的构建
    SingleFileImportLogger importLogger = new SingleFileImportLogger(config, logWriterFactory); // 创建单文件导入日志记录器实例

    List<ImportDataChunkStatus> dataChunkStatuses = // 创建数据块状态列表
        Stream.of(1, 2) // 创建包含1和2的流
            .map(id -> createDataChunkStatus(id, hasErrors)) // 将每个ID映射为数据块状态对象
            .collect(Collectors.toList()); // 将流收集为列表

    dataChunkStatuses.forEach(importLogger::onDataChunkCompleted); // 遍历每个数据块状态并调用日志记录器记录完成事件
    importLogger.onAllDataChunksCompleted(); // 调用日志记录器记录所有数据块完成事件

    assertDataChunkStatusLog(SingleFileImportLogger.SUMMARY_LOG_FILE_NAME, dataChunkStatuses); // 验证数据块状态是否正确写入汇总日志文件
  }

  private ImportDataChunkStatus createDataChunkStatus(int dataChunkId, boolean hasErrors) { // 创建测试用的数据块状态对象
    return ImportDataChunkStatus.builder() // 使用建造者模式开始构建数据块状态
        .dataChunkId(dataChunkId) // 设置数据块ID
        .startTime(Instant.now()) // 设置开始时间为当前时间
        .endTime(Instant.now()) // 设置结束时间为当前时间
        .totalRecords(100) // 设置总记录数为100
        .successCount(hasErrors ? 90 : 100) // 根据是否有错误设置成功记录数
        .failureCount(hasErrors ? 10 : 0) // 根据是否有错误设置失败记录数
        .batchCount(5) // 设置批次数为5
        .totalDurationInMilliSeconds(1000) // 设置总持续时间为1000毫秒
        .build(); // 完成数据块状态的构建
  }

  private void assertDataChunkStatusLog( // 断言数据块状态日志的方法
      String logFilePattern, List<ImportDataChunkStatus> dataChunkStatuses) throws IOException { // 参数：日志文件名模式、数据块状态列表
    assertSingleFileLog(tempDir, logFilePattern, dataChunkStatuses); // 调用单文件日志断言方法
  }

  private void assertSingleFileLog( // 断言单文件日志的通用方法
      Path tempDir, String logFileName, List<ImportDataChunkStatus> dataChunkStatuses) // 参数：临时目录、日志文件名、数据块状态列表
      throws IOException { // 声明可能抛出IO异常
    Path summaryLogFile = tempDir.resolve(logFileName); // 构建汇总日志文件路径
    assertTrue(Files.exists(summaryLogFile)); // 断言日志文件存在

    String logContent = new String(Files.readAllBytes(summaryLogFile), StandardCharsets.UTF_8); // 读取日志文件内容为UTF-8字符串
    DataLoaderObjectMapper objectMapper = new DataLoaderObjectMapper(); // 创建ObjectMapper实例用于JSON解析
    List<ImportDataChunkStatus> logEntries = // 将日志内容反序列化为数据块状态列表
        objectMapper.readValue(logContent, new TypeReference<List<ImportDataChunkStatus>>() {}); // 使用TypeReference指定泛型类型

    assertEquals(dataChunkStatuses.size(), logEntries.size()); // 断言日志条目数量与数据块状态数量一致
    for (int i = 0; i < dataChunkStatuses.size(); i++) { // 遍历每个数据块状态
      assertDataChunkStatusEquals(dataChunkStatuses.get(i), logEntries.get(i)); // 逐个断言数据块状态与日志条目相等
    } // 循环结束
  }

  private void assertDataChunkStatusEquals( // 断言数据块状态相等的方法
      ImportDataChunkStatus expected, ImportDataChunkStatus actual) { // 参数：期望的数据块状态和实际的数据块状态
    assertEquals(expected.getDataChunkId(), actual.getDataChunkId()); // 断言数据块ID匹配
    assertEquals(expected.getStartTime(), actual.getStartTime()); // 断言开始时间匹配
    assertEquals(expected.getEndTime(), actual.getEndTime()); // 断言结束时间匹配
    assertEquals(expected.getTotalRecords(), actual.getTotalRecords()); // 断言总记录数匹配
    assertEquals(expected.getSuccessCount(), actual.getSuccessCount()); // 断言成功记录数匹配
    assertEquals(expected.getFailureCount(), actual.getFailureCount()); // 断言失败记录数匹配
    assertEquals(expected.getBatchCount(), actual.getBatchCount()); // 断言批次数匹配
    assertEquals( // 断言总持续时间匹配
        expected.getTotalDurationInMilliSeconds(), // 期望的总持续时间
        actual.getTotalDurationInMilliSeconds()); // 实际的总持续时间
  } // 方法结束
} // 类结束