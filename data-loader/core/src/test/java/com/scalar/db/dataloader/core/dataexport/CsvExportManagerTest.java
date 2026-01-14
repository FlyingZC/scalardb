package com.scalar.db.dataloader.core.dataexport;

import com.scalar.db.api.DistributedTransactionManager;
import com.scalar.db.api.Result;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.api.TransactionManagerCrudOperable;
import com.scalar.db.common.ResultImpl;
import com.scalar.db.dataloader.core.FileFormat;
import com.scalar.db.dataloader.core.ScanRange;
import com.scalar.db.dataloader.core.UnitTestUtils;
import com.scalar.db.dataloader.core.dataexport.producer.ProducerTaskFactory;
import com.scalar.db.dataloader.core.dataimport.dao.ScalarDbDao;
import com.scalar.db.dataloader.core.dataimport.dao.ScalarDbDaoException;
import com.scalar.db.io.Column;
import com.scalar.db.io.IntColumn;
import com.scalar.db.io.Key;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.mockito.Spy;

public class CsvExportManagerTest { // Csv导出管理器的测试类，用于验证CsvExportManager在各种场景下的导出功能是否正常工作
  TableMetadata mockData; // 模拟的表元数据对象，用于描述表的结构信息（列名、列类型等）
  DistributedTransactionManager manager; // 分布式事务管理器，用于执行数据库扫描操作
  @Spy ScalarDbDao dao; // 使用Mockito的Spy注解创建的ScalarDbDao对象，可以部分mock其方法行为
  ProducerTaskFactory producerTaskFactory; // 生产者任务工厂，用于创建导出任务
  ExportManager exportManager; // 导出管理器实例，实际测试的对象

  @BeforeEach // JUnit5注解，在每个测试方法执行前运行，用于初始化测试环境
  void setup() { // 测试前置设置方法，初始化测试所需的模拟对象和依赖
    manager = Mockito.mock(DistributedTransactionManager.class); // 创建分布式事务管理器的Mock对象
    mockData = UnitTestUtils.createTestTableMetadata(); // 使用工具类创建测试用的表元数据
    dao = Mockito.mock(ScalarDbDao.class); // 创建ScalarDbDao的Mock对象
    producerTaskFactory = new ProducerTaskFactory(null, true); // 创建生产者任务工厂实例，传入null和true参数
  }

  @Test // JUnit5注解，标记这是一个测试方法
  void startExport_givenValidDataWithoutPartitionKey_shouldGenerateOutputFile() // 测试方法：在没有分区键的情况下，给定有效数据时应该生成输出文件
      throws IOException, ScalarDbDaoException { // 声明可能抛出IO异常和ScalarDbDao异常
    exportManager = new CsvExportManager(manager, dao, producerTaskFactory); // 创建CsvExportManager实例，传入事务管理器、dao和生产者工厂
    TransactionManagerCrudOperable.Scanner scanner = // 声明扫描器变量，用于迭代查询结果
        Mockito.mock(TransactionManagerCrudOperable.Scanner.class); // 创建扫描器的Mock对象
    String filePath = Paths.get("").toAbsolutePath() + "/output.csv"; // 构造输出文件的绝对路径
    Map<String, Column<?>> values = UnitTestUtils.createTestValues(); // 使用工具类创建测试用的列值映射
    Result result = new ResultImpl(values, mockData); // 创建结果对象，包含列值和表元数据
    List<Result> results = Collections.singletonList(result); // 将单个结果包装成列表
    ExportOptions exportOptions = // 创建导出选项对象
        ExportOptions.builder("namespace", "table", null, FileFormat.CSV) // 使用Builder模式构建导出选项，指定命名空间、表名、无分区键和CSV格式
            .sortOrders(Collections.emptyList()) // 设置排序顺序为空列表
            .scanRange(new ScanRange(null, null, false, false)) // 设置扫描范围为全表扫描
            .build(); // 构建导出选项对象

    Mockito.when( // 设置Mock对象的when条件，当调用dao.createScanner方法时
            dao.createScanner( // 调用dao的创建扫描器方法
                exportOptions.getNamespace(), // 传入命名空间
                exportOptions.getTableName(), // 传入表名
                exportOptions.getProjectionColumns(), // 传入投影列
                exportOptions.getLimit(), // 传入限制数量
                manager)) // 传入事务管理器
        .thenReturn(scanner); // 返回Mock的扫描器对象
    Mockito.when(scanner.iterator()).thenReturn(results.iterator()); // 设置当调用扫描器的iterator方法时返回结果列表的迭代器
    try (BufferedWriter writer = // 使用try-with-resources创建缓冲写入器，自动管理资源
        new BufferedWriter( // 创建缓冲写入器，提高写入性能
            Files.newBufferedWriter( // 创建文件缓冲写入器
                Paths.get(filePath), // 传入文件路径
                Charset.defaultCharset(), // 使用默认字符集编码
                StandardOpenOption.CREATE, // 如果文件不存在则创建
                StandardOpenOption.APPEND))) { // 如果文件存在则追加写入
      exportManager.startExport(exportOptions, mockData, writer); // 调用导出管理器的startExport方法开始导出
    }
    File file = new File(filePath); // 创建文件对象
    Assertions.assertTrue(file.exists()); // 断言文件存在
    Assertions.assertTrue(file.delete()); // 断言文件删除成功
  }

  @Test // JUnit5注解，标记这是一个测试方法
  void startExport_givenPartitionKey_shouldGenerateOutputFile() // 测试方法：在有分区键的情况下应该生成输出文件
      throws IOException, ScalarDbDaoException { // 声明可能抛出IO异常和ScalarDbDao异常
    producerTaskFactory = new ProducerTaskFactory(",", false); // 创建生产者任务工厂，指定分隔符为逗号且不包含头信息
    exportManager = new CsvExportManager(manager, dao, producerTaskFactory); // 创建CsvExportManager实例
    TransactionManagerCrudOperable.Scanner scanner = // 声明扫描器变量
        Mockito.mock(TransactionManagerCrudOperable.Scanner.class); // 创建扫描器的Mock对象
    String filePath = Paths.get("").toAbsolutePath() + "/output.csv"; // 构造输出文件的绝对路径
    Map<String, Column<?>> values = UnitTestUtils.createTestValues(); // 创建测试用的列值映射
    Result result = new ResultImpl(values, mockData); // 创建结果对象
    List<Result> results = Collections.singletonList(result); // 将结果包装成列表

    ExportOptions exportOptions = // 创建导出选项对象
        ExportOptions.builder( // 使用Builder模式
                "namespace", // 指定命名空间
                "table", // 指定表名
                Key.newBuilder().add(IntColumn.of("col1", 1)).build(), // 构建分区键，包含col1列值为1
                FileFormat.CSV) // 指定文件格式为CSV
            .sortOrders(Collections.emptyList()) // 设置排序顺序为空
            .scanRange(new ScanRange(null, null, false, false)) // 设置扫描范围
            .build(); // 构建导出选项

    Mockito.when( // 设置Mock条件
            dao.createScanner( // 调用dao的创建扫描器方法
                exportOptions.getNamespace(), // 传入命名空间
                exportOptions.getTableName(), // 传入表名
                exportOptions.getScanPartitionKey(), // 传入扫描分区键
                exportOptions.getScanRange(), // 传入扫描范围
                exportOptions.getSortOrders(), // 传入排序顺序
                exportOptions.getProjectionColumns(), // 传入投影列
                exportOptions.getLimit(), // 传入限制数量
                manager)) // 传入事务管理器
        .thenReturn(scanner); // 返回Mock扫描器
    Mockito.when(scanner.iterator()).thenReturn(results.iterator()); // 设置扫描器的迭代器返回结果迭代器
    try (BufferedWriter writer = // 创建缓冲写入器
        new BufferedWriter( // 包装缓冲写入器
            Files.newBufferedWriter( // 创建文件写入器
                Paths.get(filePath), // 传入文件路径
                Charset.defaultCharset(), // 使用默认字符集
                StandardOpenOption.CREATE, // 创建文件
                StandardOpenOption.APPEND))) { // 追加写入
      exportManager.startExport(exportOptions, mockData, writer); // 执行导出操作
    }
    File file = new File(filePath); // 创建文件对象
    Assertions.assertTrue(file.exists()); // 断言文件存在
    Assertions.assertTrue(file.delete()); // 断言文件删除成功
  }

  @Test // JUnit5注解，标记这是一个测试方法
  void startExport_givenNoHeaderRequired_shouldGenerateOutputFileWithoutHeader() throws Exception { // 测试方法：当不需要表头时应该生成不带表头的输出文件
    String expectedFirstLine = // 期望的第一行内容，包含所有列的值
        "9007199254740992,2147483647,true,0.000000000000000000000000000000000000000000001401298464324817,0.0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000049,test value,YmxvYiB0ZXN0IHZhbHVl,2000-01-01,01:01:01,2000-01-01T01:01,1970-01-21T03:20:41.740Z,0.000000000000000000000000000000000000000000001401298464324817,0.0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000049,test value,YmxvYiB0ZXN0IHZhbHVl,txt value 464654654,2147483647,2147483647,9007199254740992,9007199254740992,test value,2147483647,2147483647,9007199254740992,9007199254740992"; // 包含bigint、int、boolean、double、float、text、blob、date、time、timestamp等各种数据类型的测试值

    runExportAndAssertFirstLine(true, expectedFirstLine); // 调用辅助方法执行导出并断言第一行内容，传入true表示不包含表头
  }

  @Test // JUnit5注解，标记这是一个测试方法
  void startExport_givenHeaderRequired_shouldGenerateOutputFileWithHeader() throws Exception { // 测试方法：当需要表头时应该生成带表头的输出文件
    String expectedFirstLine = // 期望的第一行内容，即表头行
        "col1,col2,col3,col4,col5,col6,col7,col8,col9,col10,col11,before_col4,before_col5,before_col6,before_col7,tx_id,tx_state,tx_version,tx_prepared_at,tx_committed_at,before_tx_id,before_tx_state,before_tx_version,before_tx_prepared_at,before_tx_committed_at"; // 包含所有列名的表头，包括普通列和事务元数据列

    runExportAndAssertFirstLine(false, expectedFirstLine); // 调用辅助方法执行导出并断言第一行内容，传入false表示包含表头
  }

  private void runExportAndAssertFirstLine(boolean excludeHeader, String expectedFirstLine) // 私有辅助方法：执行导出操作并断言输出文件的第一行内容是否符合预期
      throws Exception { // 声明可能抛出异常
    // Arrange // AAA测试模式中的Arrange阶段，准备测试数据和环境
    producerTaskFactory = new ProducerTaskFactory(",", false); // 创建生产者任务工厂，指定逗号分隔符
    exportManager = new CsvExportManager(manager, dao, producerTaskFactory); // 创建CsvExportManager实例
    TransactionManagerCrudOperable.Scanner scanner = // 声明扫描器变量
        Mockito.mock(TransactionManagerCrudOperable.Scanner.class); // 创建扫描器的Mock对象
    String filePath = Paths.get("").toAbsolutePath() + "/output.csv"; // 构造输出文件路径
    Map<String, Column<?>> values = UnitTestUtils.createTestValues(); // 创建测试用的列值映射
    Result result = new ResultImpl(values, mockData); // 创建结果对象
    List<Result> results = Collections.singletonList(result); // 将结果包装成列表

    ExportOptions exportOptions = // 创建导出选项对象
        ExportOptions.builder( // 使用Builder模式
                "namespace", // 指定命名空间
                "table", // 指定表名
                Key.newBuilder().add(IntColumn.of("col1", 1)).build(), // 构建分区键
                FileFormat.CSV) // 指定CSV格式
            .sortOrders(Collections.emptyList()) // 设置排序顺序
            .scanRange(new ScanRange(null, null, false, false)) // 设置扫描范围
            .delimiter(",") // 设置分隔符为逗号
            .excludeHeaderRow(excludeHeader) // 设置是否排除表头行
            .build(); // 构建导出选项

    Mockito.when( // 设置Mock条件
            dao.createScanner( // 调用dao的创建扫描器方法
                exportOptions.getNamespace(), // 传入命名空间
                exportOptions.getTableName(), // 传入表名
                exportOptions.getScanPartitionKey(), // 传入分区键
                exportOptions.getScanRange(), // 传入扫描范围
                exportOptions.getSortOrders(), // 传入排序顺序
                exportOptions.getProjectionColumns(), // 传入投影列
                exportOptions.getLimit(), // 传入限制数量
                manager)) // 传入事务管理器
        .thenReturn(scanner); // 返回Mock扫描器
    Mockito.when(scanner.iterator()).thenReturn(results.iterator()); // 设置扫描器的迭代器
    try (BufferedWriter writer = // 创建缓冲写入器
        Files.newBufferedWriter( // 创建文件写入器
            Paths.get(filePath), // 传入文件路径
            Charset.defaultCharset(), // 使用默认字符集
            StandardOpenOption.CREATE, // 创建文件
            StandardOpenOption.TRUNCATE_EXISTING)) { // 如果文件存在则截断（清空）
      exportManager.startExport(exportOptions, mockData, writer); // 执行导出操作
    }
    File file = new File(filePath); // 创建文件对象
    Assertions.assertTrue(file.exists()); // 断言文件存在
    try (BufferedReader br = Files.newBufferedReader(file.toPath(), Charset.defaultCharset())) { // 使用try-with-resources创建缓冲读取器读取文件
      String firstLine = br.readLine(); // 读取第一行内容
      Assertions.assertEquals(expectedFirstLine, firstLine); // 断言第一行内容与期望值相等
    } finally { // finally块确保资源清理
      Assertions.assertTrue(file.delete()); // 断言文件删除成功
    }
  }
}