package com.scalar.db.dataloader.core.dataimport.processor; // 导入JsonLinesImportProcessor类的包声明，该类负责处理JSON Lines格式的数据导入

import static org.mockito.Mockito.mock; // 静态导入mockito的mock方法，用于创建模拟对象
import static org.mockito.Mockito.when; // 静态导入mockito的when方法，用于配置模拟对象的行为

import com.scalar.db.api.DistributedTransaction; // 导入DistributedTransaction接口，表示分布式事务
import com.scalar.db.api.DistributedTransactionManager; // 导入DistributedTransactionManager接口，用于管理分布式事务
import com.scalar.db.api.TableMetadata; // 导入TableMetadata类，表示表的元数据信息
import com.scalar.db.dataloader.core.FileFormat; // 导入FileFormat枚举，定义支持的文件格式（包括JSONL）
import com.scalar.db.dataloader.core.TransactionMode; // 导入TransactionMode枚举，定义事务模式（SINGLE_CRUD或CONSENSUS_COMMIT）
import com.scalar.db.dataloader.core.UnitTestUtils; // 导入UnitTestUtils工具类，提供单元测试辅助方法
import com.scalar.db.dataloader.core.dataimport.ImportMode; // 导入ImportMode枚举，定义导入模式（INSERT、UPSERT等）
import com.scalar.db.dataloader.core.dataimport.ImportOptions; // 导入ImportOptions类，封装数据导入的各种配置选项
import com.scalar.db.dataloader.core.dataimport.controlfile.ControlFileValidationLevel; // 导入ControlFileValidationLevel枚举，定义控制文件验证级别
import com.scalar.db.dataloader.core.dataimport.dao.ScalarDbDao; // 导入ScalarDbDao类，提供对ScalarDB数据库的访问操作
import com.scalar.db.dataloader.core.dataimport.dao.ScalarDbDaoException; // 导入ScalarDbDaoException类，表示DAO操作异常
import com.scalar.db.dataloader.core.dataimport.log.LogMode; // 导入LogMode枚举，定义日志记录模式
import com.scalar.db.exception.transaction.TransactionException; // 导入TransactionException类，表示事务处理异常
import java.util.HashMap; // 导入HashMap类，用于存储键值对映射
import java.util.Map; // 导入Map接口，定义映射集合的通用接口
import org.junit.jupiter.api.Assertions; // 导入Assertions类，提供断言方法用于验证测试结果
import org.junit.jupiter.api.BeforeEach; // 导入BeforeEach注解，标记在每个测试方法执行前运行的初始化方法
import org.junit.jupiter.api.Test; // 导入Test注解，标记测试方法
import org.mockito.Mock; // 导入Mock注解，用于自动创建模拟对象
import org.mockito.Mockito; // 导入Mockito类，提供模拟对象的核心功能

class JsonLinesImportProcessorTest { // 测试类：用于测试JsonLinesImportProcessor的功能，验证其处理JSON Lines格式数据导入的正确性
  @Mock private ImportProcessorParams params; // 模拟的ImportProcessorParams对象，包含导入处理器所需的参数配置
  @Mock ImportOptions importOptions; // 模拟的ImportOptions对象，封装数据导入的各种配置选项（如导入模式、文件格式等）
  @Mock Map<String, TableMetadata> tableMetadataByTableName; // 模拟的Map对象，存储表名到表元数据的映射关系
  @Mock TableColumnDataTypes tableColumnDataTypes; // 模拟的TableColumnDataTypes对象，存储表的列数据类型信息

  ScalarDbDao dao; // ScalarDbDao实例，用于执行数据库操作（如get、put等）
  DistributedTransactionManager distributedTransactionManager; // 分布式事务管理器实例，用于启动和管理分布式事务
  JsonLinesImportProcessor jsonLinesImportProcessor; // 待测试的JsonLinesImportProcessor实例，负责处理JSON Lines格式的数据导入

  @BeforeEach // 在每个测试方法执行前运行，初始化测试环境和模拟对象
  void setup() throws ScalarDbDaoException, TransactionException { // 设置方法：初始化测试所需的模拟对象和配置
    dao = Mockito.mock(ScalarDbDao.class); // 创建ScalarDbDao的模拟对象
    distributedTransactionManager = mock(DistributedTransactionManager.class); // 创建分布式事务管理器的模拟对象
    DistributedTransaction distributedTransaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象
    when(distributedTransactionManager.start()).thenReturn(distributedTransaction); // 配置事务管理器：当调用start()方法时返回模拟的分布式事务
    tableMetadataByTableName = new HashMap<>(); // 创建HashMap实例用于存储表元数据
    tableMetadataByTableName.put("namespace.table", UnitTestUtils.createTestTableMetadata()); // 向Map中添加测试表的元数据，键为"namespace.table"
    tableColumnDataTypes = UnitTestUtils.getTableColumnData(); // 获取测试表的列数据类型信息
    importOptions = // 构建ImportOptions配置对象，设置数据导入的各项参数
        ImportOptions.builder() // 开始构建ImportOptions对象
            .importMode(ImportMode.UPSERT) // 设置导入模式为UPSERT（存在则更新，不存在则插入）
            .fileFormat(FileFormat.JSONL) // 设置文件格式为JSONL（JSON Lines，每行一个JSON对象）
            .controlFile(UnitTestUtils.getControlFile()) // 设置控制文件，用于验证数据导入的规则
            .controlFileValidationLevel(ControlFileValidationLevel.MAPPED) // 设置控制文件验证级别为MAPPED（仅验证映射的字段）
            .namespace("namespace") // 设置命名空间为"namespace"
            .transactionBatchSize(1) // 设置事务批处理大小为1（每个事务处理1条记录）
            .dataChunkSize(5) // 设置数据块大小为5（每个数据块包含5条记录）
            .tableName("table") // 设置表名为"table"
            .maxThreads(8) // 设置最大线程数为8（并发处理数据导入）
            .dataChunkQueueSize(256) // 设置数据块队列大小为256（队列中最多缓存256个数据块）
            .logMode(LogMode.SINGLE_FILE) // 设置日志模式为SINGLE_FILE（所有日志写入单个文件）
            .build(); // 完成ImportOptions对象的构建
    Mockito.when( // 配置mock对象：当调用dao的get方法时（使用分布式事务管理器）
            dao.get( // 调用dao的get方法获取数据
                "namespace", // 命名空间参数
                "table", // 表名参数
                UnitTestUtils.getPartitionKey(1), // 分区键参数（值为1）
                UnitTestUtils.getClusteringKey(), // 聚集键参数
                distributedTransactionManager)) // 分布式事务管理器参数
        .thenReturn(UnitTestUtils.getResult(1)); // 返回测试结果数据（ID为1）
    Mockito.when( // 配置mock对象：当调用dao的get方法时（使用分布式事务）
            dao.get( // 调用dao的get方法获取数据
                "namespace", // 命名空间参数
                "table", // 表名参数
                UnitTestUtils.getPartitionKey(1), // 分区键参数（值为1）
                UnitTestUtils.getClusteringKey(), // 聚集键参数
                distributedTransaction)) // 分布式事务参数
        .thenReturn(UnitTestUtils.getResult(1)); // 返回测试结果数据（ID为1）
  }

  @Test // 标记为测试方法：测试在SINGLE_CRUD事务模式下处理JSON Lines数据导入
  void test_importProcessWithSingleCrud() { // 测试方法：验证使用单次CRUD操作模式导入数据时不会抛出异常
    params = // 构建ImportProcessorParams参数对象
        ImportProcessorParams.builder() // 开始构建参数对象
            .transactionMode(TransactionMode.SINGLE_CRUD) // 设置事务模式为SINGLE_CRUD（每次操作独立执行，不使用事务）
            .importOptions(importOptions) // 设置导入选项配置
            .dao(dao) // 设置DAO对象用于数据库操作
            .distributedTransactionManager(distributedTransactionManager) // 设置分布式事务管理器
            .tableColumnDataTypes(tableColumnDataTypes) // 设置表的列数据类型信息
            .tableMetadataByTableName(tableMetadataByTableName) // 设置表名到元数据的映射
            .build(); // 完成参数对象的构建
    jsonLinesImportProcessor = new JsonLinesImportProcessor(params); // 创建JsonLinesImportProcessor实例，传入配置参数
    Assertions.assertDoesNotThrow( // 断言：验证执行过程不会抛出任何异常
        () -> { // Lambda表达式：执行可能抛出异常的代码块
          jsonLinesImportProcessor.process(5, 1, UnitTestUtils.getJsonLinesReader()); // 调用process方法处理数据导入，参数：总记录数5、当前批次1、JSON Lines读取器
        }); // 结束Lambda表达式
  }

  @Test // 标记为测试方法：测试在CONSENSUS_COMMIT事务模式下处理JSON Lines数据导入
  void test_importProcessWithConsensusCommit() { // 测试方法：验证使用共识提交事务模式导入数据时不会抛出异常
    params = // 构建ImportProcessorParams参数对象
        ImportProcessorParams.builder() // 开始构建参数对象
            .transactionMode(TransactionMode.CONSENSUS_COMMIT) // 设置事务模式为CONSENSUS_COMMIT（使用分布式事务保证ACID特性）
            .importOptions(importOptions) // 设置导入选项配置
            .dao(dao) // 设置DAO对象用于数据库操作
            .distributedTransactionManager(distributedTransactionManager) // 设置分布式事务管理器
            .tableColumnDataTypes(tableColumnDataTypes) // 设置表的列数据类型信息
            .tableMetadataByTableName(tableMetadataByTableName) // 设置表名到元数据的映射
            .build(); // 完成参数对象的构建
    jsonLinesImportProcessor = new JsonLinesImportProcessor(params); // 创建JsonLinesImportProcessor实例，传入配置参数
    Assertions.assertDoesNotThrow( // 断言：验证执行过程不会抛出任何异常
        () -> { // Lambda表达式：执行可能抛出异常的代码块
          jsonLinesImportProcessor.process(5, 1, UnitTestUtils.getJsonLinesReader()); // 调用process方法处理数据导入，参数：总记录数5、当前批次1、JSON Lines读取器
        }); // 结束Lambda表达式
  }
} // 结束测试类定义