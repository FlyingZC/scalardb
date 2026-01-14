package com.scalar.db.dataloader.core.dataimport.processor;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.scalar.db.api.DistributedTransaction;
import com.scalar.db.api.DistributedTransactionManager;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.dataloader.core.FileFormat;
import com.scalar.db.dataloader.core.TransactionMode;
import com.scalar.db.dataloader.core.UnitTestUtils;
import com.scalar.db.dataloader.core.dataimport.ImportMode;
import com.scalar.db.dataloader.core.dataimport.ImportOptions;
import com.scalar.db.dataloader.core.dataimport.controlfile.ControlFileValidationLevel;
import com.scalar.db.dataloader.core.dataimport.dao.ScalarDbDao;
import com.scalar.db.dataloader.core.dataimport.dao.ScalarDbDaoException;
import com.scalar.db.dataloader.core.dataimport.log.LogMode;
import com.scalar.db.exception.transaction.TransactionException;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.Mockito;

class CsvImportProcessorTest { // Csv导入处理器的单元测试类，用于测试CSV格式数据的导入功能
  @Mock private ImportProcessorParams params; // 模拟的导入处理器参数对象，包含导入所需的所有配置信息
  @Mock ImportOptions importOptions; // 模拟的导入选项对象，定义导入模式、文件格式等配置
  @Mock Map<String, TableMetadata> tableMetadataByTableName; // 模拟的表元数据映射，按表名存储表结构信息
  @Mock TableColumnDataTypes tableColumnDataTypes; // 模拟的表列数据类型信息，用于数据类型转换

  ScalarDbDao dao; // ScalarDB数据访问对象，用于执行数据库操作
  DistributedTransactionManager distributedTransactionManager; // 分布式事务管理器，用于管理事务生命周期
  CsvImportProcessor csvImportProcessor; // CSV导入处理器实例，负责执行CSV数据导入逻辑

  @BeforeEach // 在每个测试方法执行前运行的初始化方法
  void setup() throws ScalarDbDaoException, TransactionException { // 测试环境设置方法，初始化所有模拟对象和测试数据
    dao = Mockito.mock(ScalarDbDao.class); // 创建ScalarDB数据访问对象的模拟实例
    distributedTransactionManager = mock(DistributedTransactionManager.class); // 创建分布式事务管理器的模拟实例
    DistributedTransaction distributedTransaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟实例
    when(distributedTransactionManager.start()).thenReturn(distributedTransaction); // 设置模拟行为：当调用事务管理器的start方法时返回模拟的事务对象
    tableMetadataByTableName = new HashMap<>(); // 初始化表元数据映射为空的HashMap
    tableMetadataByTableName.put("namespace.table", UnitTestUtils.createTestTableMetadata()); // 向映射中添加测试表的元数据
    tableColumnDataTypes = UnitTestUtils.getTableColumnData(); // 获取测试用的表列数据类型信息
    importOptions = // 构建导入选项对象，配置所有导入相关的参数
        ImportOptions.builder()
            .importMode(ImportMode.UPSERT) // 设置导入模式为UPSERT（存在则更新，不存在则插入）
            .fileFormat(FileFormat.CSV) // 设置文件格式为CSV
            .controlFile(UnitTestUtils.getControlFile()) // 设置控制文件用于验证导入数据
            .controlFileValidationLevel(ControlFileValidationLevel.MAPPED) // 设置控制文件验证级别为MAPPED（映射验证）
            .namespace("namespace") // 设置命名空间为"namespace"
            .transactionBatchSize(1) // 设置事务批处理大小为1
            .dataChunkSize(5) // 设置数据块大小为5
            .tableName("table") // 设置表名为"table"
            .logMode(LogMode.SINGLE_FILE) // 设置日志模式为单文件模式
            .maxThreads(8) // 设置最大线程数为8
            .dataChunkQueueSize(256) // 设置数据块队列大小为256
            .build(); // 构建导入选项对象
    Mockito.when( // 设置模拟行为：当使用事务管理器调用dao.get方法时返回测试结果
            dao.get(
                "namespace", // 命名空间
                "table", // 表名
                UnitTestUtils.getPartitionKey(1), // 分区键
                UnitTestUtils.getClusteringKey(), // 聚集键
                distributedTransactionManager)) // 事务管理器
        .thenReturn(UnitTestUtils.getResult(1)); // 返回测试结果
    Mockito.when( // 设置模拟行为：当使用分布式事务调用dao.get方法时返回测试结果
            dao.get(
                "namespace", // 命名空间
                "table", // 表名
                UnitTestUtils.getPartitionKey(1), // 分区键
                UnitTestUtils.getClusteringKey(), // 聚集键
                distributedTransaction)) // 分布式事务
        .thenReturn(UnitTestUtils.getResult(1)); // 返回测试结果
  }

  @Test // 标注为测试方法
  void test_importProcessWithSingleCrud() { // 测试使用单次CRUD模式进行CSV导入的功能
    params = // 构建导入处理器参数对象
        ImportProcessorParams.builder()
            .transactionMode(TransactionMode.SINGLE_CRUD) // 设置事务模式为单次CRUD
            .importOptions(importOptions) // 设置导入选项
            .dao(dao) // 设置数据访问对象
            .distributedTransactionManager(distributedTransactionManager) // 设置分布式事务管理器
            .tableColumnDataTypes(tableColumnDataTypes) // 设置表列数据类型
            .tableMetadataByTableName(tableMetadataByTableName) // 设置表元数据映射
            .build(); // 构建参数对象
    csvImportProcessor = new CsvImportProcessor(params); // 创建CSV导入处理器实例
    Assertions.assertDoesNotThrow( // 断言执行过程不会抛出异常
        () -> { // 执行lambda表达式中的代码
          csvImportProcessor.process(5, 1, UnitTestUtils.getCsvReader()); // 调用导入处理器的process方法，处理5行数据，起始索引为1，使用测试CSV读取器
        }); // 结束lambda表达式
  }

  @Test // 标注为测试方法
  void test_importProcessWithConsensusCommit() { // 测试使用共识提交模式进行CSV导入的功能
    params = // 构建导入处理器参数对象
        ImportProcessorParams.builder()
            .transactionMode(TransactionMode.CONSENSUS_COMMIT) // 设置事务模式为共识提交
            .importOptions(importOptions) // 设置导入选项
            .dao(dao) // 设置数据访问对象
            .distributedTransactionManager(distributedTransactionManager) // 设置分布式事务管理器
            .tableColumnDataTypes(tableColumnDataTypes) // 设置表列数据类型
            .tableMetadataByTableName(tableMetadataByTableName) // 设置表元数据映射
            .build(); // 构建参数对象
    csvImportProcessor = new CsvImportProcessor(params); // 创建CSV导入处理器实例
    Assertions.assertDoesNotThrow( // 断言执行过程不会抛出异常
        () -> { // 执行lambda表达式中的代码
          csvImportProcessor.process(5, 1, UnitTestUtils.getCsvReader()); // 调用导入处理器的process方法，处理5行数据，起始索引为1，使用测试CSV读取器
        }); // 结束lambda表达式
  }
}
