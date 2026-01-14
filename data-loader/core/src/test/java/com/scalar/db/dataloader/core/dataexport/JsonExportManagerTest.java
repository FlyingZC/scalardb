package com.scalar.db.dataloader.core.dataexport; // 声明该测试类所属的包路径，位于dataexport子模块中
// 导入ScalarDB分布式事务管理器接口，用于管理事务操作
import com.scalar.db.api.DistributedTransactionManager;
// 导入ScalarDB结果接口，表示数据库查询返回的单条记录
import com.scalar.db.api.Result;
// 导入表元数据接口，包含表的结构信息如列定义、分区键等
import com.scalar.db.api.TableMetadata;
// 导入事务管理器的可CRUD操作接口，提供扫描等数据访问能力
import com.scalar.db.api.TransactionManagerCrudOperable;
// 导入结果实现类，用于创建测试用的结果对象
import com.scalar.db.common.ResultImpl;
// 导入文件格式枚举，定义支持的导出文件类型如JSON、CSV等
import com.scalar.db.dataloader.core.FileFormat;
// 导入扫描范围类，定义数据导出的扫描边界条件
import com.scalar.db.dataloader.core.ScanRange;
// 导入单元测试工具类，提供创建测试数据和元数据的辅助方法
import com.scalar.db.dataloader.core.UnitTestUtils;
// 导入生产者任务工厂，用于创建数据导出任务的生产者对象
import com.scalar.db.dataloader.core.dataexport.producer.ProducerTaskFactory;
// 导入ScalarDB数据访问对象，封装对底层数据库的CRUD操作
import com.scalar.db.dataloader.core.dataimport.dao.ScalarDbDao;
// 导入ScalarDB DAO异常类，定义数据访问操作可能抛出的异常
import com.scalar.db.dataloader.core.dataimport.dao.ScalarDbDaoException;
// 导入ScalarDB列接口，表示数据库表中的列定义
import com.scalar.db.io.Column;
// 导入整数列实现类，用于创建整数类型的列值
import com.scalar.db.io.IntColumn;
// 导入键类，表示数据库表的分区键或聚类键
import com.scalar.db.io.Key;
// 导入Java缓冲写入器，用于高效写入文本数据到文件
import java.io.BufferedWriter;
// 导入Java文件类，用于文件系统操作如检查文件存在、删除文件
import java.io.File;
// 导入Java IO异常类，处理文件读写操作中的错误
import java.io.IOException;
// 导入字符集类，用于指定文件编码格式
import java.nio.charset.Charset;
// 导入文件工具类，提供文件路径操作和文件创建功能
import java.nio.file.Files;
// 导入路径类，用于表示和操作文件系统路径
import java.nio.file.Paths;
// 导入标准打开选项枚举，定义文件打开模式如创建、追加等
import java.nio.file.StandardOpenOption;
// 导入Java集合工具类，提供不可变集合等静态方法
import java.util.Collections;
// 导入列表接口，表示有序的元素集合
import java.util.List;
// 导入映射接口，表示键值对集合
import java.util.Map;
// 导入JUnit断言类，提供测试验证方法如assertTrue、assertEquals
import org.junit.jupiter.api.Assertions;
// 导入JUnit前置注解，标记在每个测试方法执行前运行的方法
import org.junit.jupiter.api.BeforeEach;
// 导入JUnit测试注解，标记测试方法
import org.junit.jupiter.api.Test;
// 导入Mockito模拟框架，用于创建模拟对象
import org.mockito.Mockito;
// 导入Mockito间谍注解，用于部分模拟对象以保留真实行为
import org.mockito.Spy;

public class JsonExportManagerTest { // JsonExportManager测试类，用于验证JSON格式数据导出管理器的功能正确性

  TableMetadata mockData; // 模拟的表元数据对象，用于测试数据导出时的表结构信息
  DistributedTransactionManager manager; // 分布式事务管理器模拟对象，用于管理导出过程中的事务
  @Spy ScalarDbDao dao; // 使用Spy注解的ScalarDbDao对象，可以部分模拟真实行为同时保留部分真实实现
  ProducerTaskFactory producerTaskFactory; // 生产者任务工厂，用于创建数据导出任务的生产者
  ExportManager exportManager; // 导出管理器接口，实际使用JsonExportManager实现类进行测试

  @BeforeEach // JUnit5注解，标记在每个测试方法执行前运行的初始化方法
  void setup() { // 测试初始化方法，在每个测试用例执行前准备测试环境和模拟对象
    manager = Mockito.mock(DistributedTransactionManager.class); // 使用Mockito创建分布式事务管理器的模拟对象
    mockData = UnitTestUtils.createTestTableMetadata(); // 使用测试工具类创建测试用的表元数据对象
    dao = Mockito.mock(ScalarDbDao.class); // 使用Mockito创建ScalarDbDao的模拟对象
    producerTaskFactory = new ProducerTaskFactory(null, true); // 创建生产者任务工厂实例，传入null和true参数
  }

  @Test // JUnit5注解，标记该方法为测试用例
  void startExport_givenValidDataWithoutPartitionKey_shouldGenerateOutputFile() // 测试方法：验证在没有分区键的情况下，给定有效数据能够成功生成输出文件
      throws IOException, ScalarDbDaoException { // 声明方法可能抛出IO异常和ScalarDbDao异常
    exportManager = new JsonExportManager(manager, dao, producerTaskFactory); // 创建JsonExportManager实例，传入事务管理器、DAO和生产者工厂
    TransactionManagerCrudOperable.Scanner scanner = // 创建扫描器模拟对象，用于模拟数据库扫描操作
        Mockito.mock(TransactionManagerCrudOperable.Scanner.class);
    String filePath = Paths.get("").toAbsolutePath() + "/output.json"; // 构建输出文件的绝对路径，文件名为output.json
    Map<String, Column<?>> values = UnitTestUtils.createTestValues(); // 使用测试工具类创建测试用的列值映射数据
    Result result = new ResultImpl(values, mockData); // 使用列值和表元数据创建结果对象，表示数据库中的一条记录
    List<Result> results = Collections.singletonList(result); // 将单个结果对象包装成单元素列表，模拟查询结果集

    ExportOptions exportOptions = // 构建导出选项对象，配置导出参数
        ExportOptions.builder("namespace", "table", null, FileFormat.JSON) // 使用建造者模式创建，指定命名空间、表名、无分区键、JSON格式
            .sortOrders(Collections.emptyList()) // 设置排序列表为空，表示不进行排序
            .scanRange(new ScanRange(null, null, false, false)) // 设置扫描范围为全表扫描，无起始和结束限制
            .build(); // 完成导出选项对象的构建

    Mockito.when( // 使用Mockito的when方法配置模拟对象的行为
            dao.createScanner( // 当调用dao的createScanner方法时
                exportOptions.getNamespace(), // 使用导出选项中的命名空间
                exportOptions.getTableName(), // 使用导出选项中的表名
                exportOptions.getProjectionColumns(), // 使用导出选项中的投影列（需要导出的列）
                exportOptions.getLimit(), // 使用导出选项中的记录数限制
                manager)) // 使用传入的事务管理器
        .thenReturn(scanner); // 返回之前创建的扫描器模拟对象
    Mockito.when(scanner.iterator()).thenReturn(results.iterator()); // 配置扫描器的iterator方法返回结果集的迭代器
    try (BufferedWriter writer = // 使用try-with-resources语句创建缓冲写入器，确保资源自动关闭
        new BufferedWriter( // 创建缓冲写入器，提高写入性能
            Files.newBufferedWriter( // 使用Files工具类创建缓冲写入器
                Paths.get(filePath), // 指定输出文件路径
                Charset.defaultCharset(), // 显式使用系统默认字符集
                StandardOpenOption.CREATE, // 文件不存在时创建新文件
                StandardOpenOption.APPEND))) { // 如果文件已存在则追加内容
      exportManager.startExport(exportOptions, mockData, writer); // 调用导出管理器的startExport方法执行数据导出
    }
    File file = new File(filePath); // 创建文件对象，用于检查输出文件
    Assertions.assertTrue(file.exists()); // 断言输出文件已成功创建
    Assertions.assertTrue(file.delete()); // 断言成功删除测试输出文件，清理测试环境
  }

  @Test // JUnit5注解，标记该方法为测试用例
  void startExport_givenPartitionKey_shouldGenerateOutputFile() // 测试方法：验证在给定分区键的情况下，能够成功生成输出文件
      throws IOException, ScalarDbDaoException { // 声明方法可能抛出IO异常和ScalarDbDao异常
    exportManager = new JsonExportManager(manager, dao, producerTaskFactory); // 创建JsonExportManager实例
    TransactionManagerCrudOperable.Scanner scanner = // 创建扫描器模拟对象
        Mockito.mock(TransactionManagerCrudOperable.Scanner.class);
    String filePath = Paths.get("").toAbsolutePath() + "/output.json"; // 构建输出文件路径
    Map<String, Column<?>> values = UnitTestUtils.createTestValues(); // 创建测试数据
    Result result = new ResultImpl(values, mockData); // 创建结果对象
    List<Result> results = Collections.singletonList(result); // 包装成结果列表

    ExportOptions exportOptions = // 构建导出选项，这次包含分区键
        ExportOptions.builder( // 使用建造者模式
                "namespace", // 指定命名空间
                "table", // 指定表名
                Key.newBuilder().add(IntColumn.of("col1", 1)).build(), // 创建分区键，包含名为col1值为1的整数列
                FileFormat.JSON) // 指定JSON格式
            .sortOrders(Collections.emptyList()) // 设置排序列表为空
            .scanRange(new ScanRange(null, null, false, false)) // 设置扫描范围
            .build(); // 完成构建

    Mockito.when( // 配置模拟对象行为，这次使用带分区键的createScanner方法
            dao.createScanner(
                exportOptions.getNamespace(), // 使用命名空间
                exportOptions.getTableName(), // 使用表名
                exportOptions.getScanPartitionKey(), // 使用分区键
                exportOptions.getScanRange(), // 使用扫描范围
                exportOptions.getSortOrders(), // 使用排序列表
                exportOptions.getProjectionColumns(), // 使用投影列
                exportOptions.getLimit(), // 使用记录数限制
                manager)) // 使用事务管理器
        .thenReturn(scanner); // 返回扫描器模拟对象
    Mockito.when(scanner.iterator()).thenReturn(results.iterator()); // 配置扫描器返回结果迭代器
    try (BufferedWriter writer = // 创建缓冲写入器
        new BufferedWriter(
            Files.newBufferedWriter(
                Paths.get(filePath), // 指定文件路径
                Charset.defaultCharset(), // 使用默认字符集
                StandardOpenOption.CREATE, // 创建文件
                StandardOpenOption.APPEND))) { // 追加模式
      exportManager.startExport(exportOptions, mockData, writer); // 执行导出操作
    }
    File file = new File(filePath); // 创建文件对象
    Assertions.assertTrue(file.exists()); // 验证文件存在
    Assertions.assertTrue(file.delete()); // 删除测试文件
  }

  @Test // JUnit5注解，标记该方法为测试用例
  void exportOptions_withoutMaxThreadCount_shouldUseDefaultAvailableProcessors() { // 测试方法：验证在未设置最大线程数时，应使用系统默认的可用处理器数量
    // Create ExportOptions without explicitly setting maxThreadCount // 创建ExportOptions对象，不显式设置maxThreadCount
    ExportOptions exportOptions = // 构建导出选项
        ExportOptions.builder("namespace", "table", null, FileFormat.JSON) // 使用建造者模式，指定基本参数
            .sortOrders(Collections.emptyList()) // 设置排序列表为空
            .scanRange(new ScanRange(null, null, false, false)) // 设置扫描范围
            .build(); // 完成构建，此时maxThreadCount应使用默认值

    // Verify the default was applied // 验证默认值已被应用
    Assertions.assertEquals( // 断言两个值相等
        Runtime.getRuntime().availableProcessors(), // 获取系统可用的处理器数量
        exportOptions.getMaxThreadCount()); // 获取导出选项的最大线程数
  }

  @Test // JUnit5注解，标记该方法为测试用例
  void exportOptions_withExplicitMaxThreadCount_shouldUseProvidedValue() { // 测试方法：验证在显式设置最大线程数时，应使用提供的值
    // Create ExportOptions with explicit maxThreadCount // 创建ExportOptions对象，显式设置maxThreadCount
    ExportOptions exportOptions = // 构建导出选项
        ExportOptions.builder("namespace", "table", null, FileFormat.JSON) // 使用建造者模式
            .sortOrders(Collections.emptyList()) // 设置排序列表为空
            .scanRange(new ScanRange(null, null, false, false)) // 设置扫描范围
            .maxThreadCount(8) // 显式设置最大线程数为8
            .build(); // 完成构建

    // Verify the explicit value was used // 验证显式设置的值已被使用
    Assertions.assertEquals( // 断言两个值相等
        8, // 期望值为8
        exportOptions.getMaxThreadCount()); // 获取实际的最大线程数
  }
}