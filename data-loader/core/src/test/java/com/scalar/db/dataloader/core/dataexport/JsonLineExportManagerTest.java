package com.scalar.db.dataloader.core.dataexport; // 声明测试类所在的包，属于数据导出模块

import com.scalar.db.api.DistributedTransactionManager; // 导入分布式事务管理器接口，用于管理数据库事务
import com.scalar.db.api.Result; // 导入结果接口，表示数据库查询返回的单条记录
import com.scalar.db.api.TableMetadata; // 导入表元数据接口，包含表的列定义等结构信息
import com.scalar.db.api.TransactionManagerCrudOperable; // 导入事务管理器CRUD操作接口，提供扫描器等操作能力
import com.scalar.db.common.ResultImpl; // 导入结果实现类，用于构造测试用的结果对象
import com.scalar.db.dataloader.core.FileFormat; // 导入文件格式枚举，定义支持的导出文件格式类型
import com.scalar.db.dataloader.core.ScanRange; // 导入扫描范围类，定义数据扫描的起始和结束条件
import com.scalar.db.dataloader.core.UnitTestUtils; // 导入单元测试工具类，提供创建测试数据等辅助方法
import com.scalar.db.dataloader.core.dataexport.producer.ProducerTaskFactory; // 导入生产者任务工厂，用于创建导出任务
import com.scalar.db.dataloader.core.dataimport.dao.ScalarDbDao; // 导入ScalarDB数据访问对象，封装数据库操作
import com.scalar.db.dataloader.core.dataimport.dao.ScalarDbDaoException; // 导入数据访问异常类，处理DAO操作异常
import com.scalar.db.io.Column; // 导入列接口，表示数据库列的通用类型
import com.scalar.db.io.IntColumn; // 导入整型列实现，用于创建整型列值
import com.scalar.db.io.Key; // 导入键类，用于表示主键或分区键
import java.io.BufferedWriter; // 导入缓冲写入器，用于高效写入文本数据
import java.io.File; // 导入文件类，用于文件操作
import java.io.IOException; // 导入IO异常类，处理输入输出错误
import java.nio.charset.Charset; // 导入字符集类，用于指定文件编码
import java.nio.file.Files; // 导入文件工具类，提供文件操作方法
import java.nio.file.Paths; // 导入路径类，用于构建文件路径
import java.nio.file.StandardOpenOption; // 导入标准打开选项枚举，定义文件打开模式
import java.util.Collections; // 导入集合工具类，提供不可变集合等
import java.util.List; // 导入列表接口，表示有序集合
import java.util.Map; // 导入映射接口，表示键值对集合
import org.junit.jupiter.api.Assertions; // 导入断言工具类，用于测试验证
import org.junit.jupiter.api.BeforeEach; // 导入BeforeEach注解，标记在每个测试方法前执行的方法
import org.junit.jupiter.api.Test; // 导入Test注解，标记测试方法
import org.mockito.Mockito; // 导入Mockito框架，用于创建模拟对象
import org.mockito.Spy; // 导入Spy注解，用于部分模拟对象

public class JsonLineExportManagerTest { // 测试类，用于测试JsonLine导出管理器的功能，验证JSONL格式导出的正确性
  TableMetadata mockData; // 模拟表元数据对象，用于测试时提供表结构信息
  DistributedTransactionManager manager; // 分布式事务管理器对象，用于管理测试事务
  @Spy ScalarDbDao dao; // 使用Spy注解的数据访问对象，可以部分模拟或真实调用
  ProducerTaskFactory producerTaskFactory; // 生产者任务工厂对象，用于创建导出任务
  ExportManager exportManager; // 导出管理器对象，实际被测试的JsonLine导出管理器实例

  @BeforeEach // 标记在每个测试方法执行前运行的初始化方法
  void setup() { // 测试初始化方法，在每个测试前准备测试环境和模拟对象
    manager = Mockito.mock(DistributedTransactionManager.class); // 创建分布式事务管理器的模拟对象
    mockData = UnitTestUtils.createTestTableMetadata(); // 使用工具类创建测试用的表元数据
    dao = Mockito.mock(ScalarDbDao.class); // 创建数据访问对象的模拟对象
    producerTaskFactory = new ProducerTaskFactory(null, true); // 创建生产者任务工厂实例，传入null和true参数
  }

  @Test // 标记测试方法，测试不带分区键的导出功能
  void startExport_givenValidDataWithoutPartitionKey_shouldGenerateOutputFile() // 测试方法：给定有效数据但无分区键时，应该生成输出文件
      throws IOException, ScalarDbDaoException { // 声明可能抛出的异常类型：IO异常和DAO异常
    exportManager = new JsonLineExportManager(manager, dao, producerTaskFactory); // 创建JsonLine导出管理器实例，传入事务管理器、DAO和生产者工厂
    TransactionManagerCrudOperable.Scanner scanner = // 创建事务扫描器的模拟对象
        Mockito.mock(TransactionManagerCrudOperable.Scanner.class); // 模拟扫描器接口，用于返回查询结果
    String filePath = Paths.get("").toAbsolutePath() + "/output.jsonl"; // 构建输出文件路径，使用当前目录的绝对路径
    Map<String, Column<?>> values = UnitTestUtils.createTestValues(); // 使用工具类创建测试用的列值映射
    Result result = new ResultImpl(values, mockData); // 创建测试结果对象，包含列值和元数据
    List<Result> results = Collections.singletonList(result); // 将结果对象包装成单元素列表

    ExportOptions exportOptions = // 创建导出选项构建器
        ExportOptions.builder("namespace", "table", null, FileFormat.JSONL) // 指定命名空间、表名、无分区键、JSONL格式
            .sortOrders(Collections.emptyList()) // 设置排序列表为空
            .scanRange(new ScanRange(null, null, false, false)) // 设置扫描范围为全表扫描，无起始和结束限制
            .build(); // 构建导出选项对象

    Mockito.when( // 设置模拟对象的行为：当调用createScanner方法时
            dao.createScanner( // 模拟DAO创建扫描器的调用
                exportOptions.getNamespace(), // 使用导出选项中的命名空间
                exportOptions.getTableName(), // 使用导出选项中的表名
                exportOptions.getProjectionColumns(), // 使用导出选项中的投影列
                exportOptions.getLimit(), // 使用导出选项中的限制数量
                manager)) // 传入事务管理器
        .thenReturn(scanner); // 返回之前创建的模拟扫描器
    Mockito.when(scanner.iterator()).thenReturn(results.iterator()); // 设置扫描器的迭代器返回测试结果列表的迭代器
    try (BufferedWriter writer = // 使用try-with-resources创建缓冲写入器，确保资源自动关闭
        new BufferedWriter( // 创建缓冲写入器包装器
            Files.newBufferedWriter( // 创建文件缓冲写入器
                Paths.get(filePath), // 使用之前构建的文件路径
                Charset.defaultCharset(), // 使用系统默认字符集编码
                StandardOpenOption.CREATE, // 文件不存在时创建
                StandardOpenOption.APPEND))) { // 文件存在时追加模式
      exportManager.startExport(exportOptions, mockData, writer); // 调用导出管理器的startExport方法执行导出
    } // try-with-resources自动关闭写入器
    File file = new File(filePath); // 创建文件对象用于检查文件是否存在
    Assertions.assertTrue(file.exists()); // 断言文件存在，验证导出成功
    Assertions.assertTrue(file.delete()); // 断言文件删除成功，清理测试文件
  }

  @Test // 标记测试方法，测试带分区键的导出功能
  void startExport_givenPartitionKey_shouldGenerateOutputFile() // 测试方法：给定分区键时，应该生成输出文件
      throws IOException, ScalarDbDaoException { // 声明可能抛出的异常类型：IO异常和DAO异常
    exportManager = new JsonLineExportManager(manager, dao, producerTaskFactory); // 创建JsonLine导出管理器实例，传入事务管理器、DAO和生产者工厂
    TransactionManagerCrudOperable.Scanner scanner = // 创建事务扫描器的模拟对象
        Mockito.mock(TransactionManagerCrudOperable.Scanner.class); // 模拟扫描器接口，用于返回查询结果
    String filePath = Paths.get("").toAbsolutePath() + "/output.jsonl"; // 构建输出文件路径，使用当前目录的绝对路径
    Map<String, Column<?>> values = UnitTestUtils.createTestValues(); // 使用工具类创建测试用的列值映射
    Result result = new ResultImpl(values, mockData); // 创建测试结果对象，包含列值和元数据
    List<Result> results = Collections.singletonList(result); // 将结果对象包装成单元素列表

    ExportOptions exportOptions = // 创建导出选项构建器
        ExportOptions.builder( // 开始构建导出选项
                "namespace", // 指定命名空间
                "table", // 指定表名
                Key.newBuilder().add(IntColumn.of("col1", 1)).build(), // 创建分区键，包含名为col1值为1的整型列
                FileFormat.JSONL) // 指定文件格式为JSONL
            .sortOrders(Collections.emptyList()) // 设置排序列表为空
            .scanRange(new ScanRange(null, null, false, false)) // 设置扫描范围为全表扫描，无起始和结束限制
            .build(); // 构建导出选项对象

    Mockito.when( // 设置模拟对象的行为：当调用createScanner方法时
            dao.createScanner( // 模拟DAO创建扫描器的调用
                exportOptions.getNamespace(), // 使用导出选项中的命名空间
                exportOptions.getTableName(), // 使用导出选项中的表名
                exportOptions.getScanPartitionKey(), // 使用导出选项中的分区键
                exportOptions.getScanRange(), // 使用导出选项中的扫描范围
                exportOptions.getSortOrders(), // 使用导出选项中的排序列表
                exportOptions.getProjectionColumns(), // 使用导出选项中的投影列
                exportOptions.getLimit(), // 使用导出选项中的限制数量
                manager)) // 传入事务管理器
        .thenReturn(scanner); // 返回之前创建的模拟扫描器
    Mockito.when(scanner.iterator()).thenReturn(results.iterator()); // 设置扫描器的迭代器返回测试结果列表的迭代器
    try (BufferedWriter writer = // 使用try-with-resources创建缓冲写入器，确保资源自动关闭
        new BufferedWriter( // 创建缓冲写入器包装器
            Files.newBufferedWriter( // 创建文件缓冲写入器
                Paths.get(filePath), // 使用之前构建的文件路径
                Charset.defaultCharset(), // 使用系统默认字符集编码
                StandardOpenOption.CREATE, // 文件不存在时创建
                StandardOpenOption.APPEND))) { // 文件存在时追加模式
      exportManager.startExport(exportOptions, mockData, writer); // 调用导出管理器的startExport方法执行导出
    } // try-with-resources自动关闭写入器
    File file = new File(filePath); // 创建文件对象用于检查文件是否存在
    Assertions.assertTrue(file.exists()); // 断言文件存在，验证导出成功
    Assertions.assertTrue(file.delete()); // 断言文件删除成功，清理测试文件
  }
}