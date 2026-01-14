package com.scalar.db.dataloader.core.dataimport.processor; // 声明包路径，位于dataimport.processor包下，用于导入处理器相关的测试类

import static org.mockito.Mockito.mock; // 导入Mockito的mock静态方法，用于创建模拟对象
import static org.mockito.Mockito.when; // 导入Mockito的when静态方法，用于配置模拟对象的行为

import com.scalar.db.api.DistributedTransaction; // 导入ScalarDB的分布式事务接口
import com.scalar.db.api.DistributedTransactionManager; // 导入ScalarDB的分布式事务管理器接口
import com.scalar.db.api.TableMetadata; // 导入ScalarDB的表元数据接口
import com.scalar.db.dataloader.core.FileFormat; // 导入数据加载器的文件格式枚举
import com.scalar.db.dataloader.core.TransactionMode; // 导入数据加载器的事务模式枚举
import com.scalar.db.dataloader.core.UnitTestUtils; // 导入单元测试工具类，提供测试辅助方法
import com.scalar.db.dataloader.core.dataimport.ImportMode; // 导入导入模式枚举（如UPSERT、INSERT等）
import com.scalar.db.dataloader.core.dataimport.ImportOptions; // 导入导入选项配置类
import com.scalar.db.dataloader.core.dataimport.controlfile.ControlFileValidationLevel; // 导入控制文件验证级别枚举
import com.scalar.db.dataloader.core.dataimport.dao.ScalarDbDao; // 导入ScalarDB数据访问对象接口
import com.scalar.db.dataloader.core.dataimport.dao.ScalarDbDaoException; // 导入ScalarDB DAO异常类
import com.scalar.db.dataloader.core.dataimport.log.LogMode; // 导入日志模式枚举
import com.scalar.db.exception.transaction.TransactionException; // 导入ScalarDB事务异常类
import java.util.HashMap; // 导入Java的HashMap集合类
import java.util.Map; // 导入Java的Map接口
import org.junit.jupiter.api.Assertions; // 导入JUnit5的断言工具类
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，用于在每个测试方法前执行
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，用于标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于自动创建模拟对象
import org.mockito.Mockito; // 导入Mockito核心类，提供模拟对象创建和配置功能

class JsonImportProcessorTest { // 测试类，用于测试JsonImportProcessor的导入处理功能，验证JSON格式数据导入的各种场景
  @Mock private ImportProcessorParams params; // 使用Mock注解创建ImportProcessorParams的模拟对象，用于传递导入处理器参数
  @Mock ImportOptions importOptions; // 创建ImportOptions的模拟对象，用于配置导入选项
  @Mock Map<String, TableMetadata> tableMetadataByTableName; // 创建表名到表元数据映射的模拟对象，用于存储表的元数据信息
  @Mock TableColumnDataTypes tableColumnDataTypes; // 创建表列数据类型的模拟对象，用于存储表的列类型信息

  ScalarDbDao dao; // 声明ScalarDB DAO对象，用于执行数据库操作
  DistributedTransactionManager distributedTransactionManager; // 声明分布式事务管理器对象，用于管理分布式事务
  JsonImportProcessor jsonImportProcessor; // 声明JSON导入处理器对象，用于处理JSON格式数据的导入

  @BeforeEach // 在每个测试方法执行前运行，用于初始化测试环境和模拟对象
  void setup() throws ScalarDbDaoException, TransactionException { // 设置方法，初始化测试所需的模拟对象和配置
    dao = Mockito.mock(ScalarDbDao.class); // 使用Mockito创建ScalarDbDao的模拟对象
    distributedTransactionManager = mock(DistributedTransactionManager.class); // 创建分布式事务管理器的模拟对象
    DistributedTransaction distributedTransaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象
    when(distributedTransactionManager.start()).thenReturn(distributedTransaction); // 配置事务管理器启动时返回模拟的事务对象
    tableMetadataByTableName = new HashMap<>(); // 初始化表元数据映射为HashMap实例
    tableMetadataByTableName.put("namespace.table", UnitTestUtils.createTestTableMetadata()); // 向映射中添加测试表的元数据，键为"namespace.table"
    tableColumnDataTypes = UnitTestUtils.getTableColumnData(); // 获取测试表的列数据类型信息
    importOptions = // 使用Builder模式构建ImportOptions配置对象
        ImportOptions.builder() // 开始构建ImportOptions
            .importMode(ImportMode.UPSERT) // 设置导入模式为UPSERT（存在则更新，不存在则插入）
            .fileFormat(FileFormat.JSON) // 设置文件格式为JSON
            .controlFile(UnitTestUtils.getControlFile()) // 设置控制文件，用于验证导入数据
            .controlFileValidationLevel(ControlFileValidationLevel.MAPPED) // 设置控制文件验证级别为MAPPED（仅验证映射的字段）
            .namespace("namespace") // 设置命名空间为"namespace"
            .transactionBatchSize(1) // 设置事务批处理大小为1（每个事务处理1条记录）
            .dataChunkSize(5) // 设置数据块大小为5（每次处理5条记录）
            .tableName("table") // 设置表名为"table"
            .logMode(LogMode.SINGLE_FILE) // 设置日志模式为单文件模式
            .maxThreads(8) // 设置最大线程数为8
            .dataChunkQueueSize(256) // 设置数据块队列大小为256
            .build(); // 完成ImportOptions的构建
    Mockito.when( // 配置Mockito的when行为，定义dao.get方法的返回值
            dao.get( // 调用dao的get方法
                "namespace", // 命名空间参数
                "table", // 表名参数
                UnitTestUtils.getPartitionKey(1), // 获取分区键，参数为1
                UnitTestUtils.getClusteringKey(), // 获取聚类键
                distributedTransactionManager)) // 事务管理器参数
        .thenReturn(UnitTestUtils.getResult(1)); // 返回测试结果，参数为1
    Mockito.when( // 再次配置dao.get方法的返回值，使用分布式事务对象
            dao.get( // 调用dao的get方法
                "namespace", // 命名空间参数
                "table", // 表名参数
                UnitTestUtils.getPartitionKey(1), // 获取分区键，参数为1
                UnitTestUtils.getClusteringKey(), // 获取聚类键
                distributedTransaction)) // 分布式事务对象参数
        .thenReturn(UnitTestUtils.getResult(1)); // 返回测试结果，参数为1
  }

  @Test // 标记为测试方法，测试使用单一CRUD模式进行JSON导入处理
  void test_importProcessWithSingleCrud() { // 测试方法，验证在SINGLE_CRUD事务模式下，JsonImportProcessor能够正确处理JSON数据导入
    params = // 使用Builder模式构建ImportProcessorParams参数对象
        ImportProcessorParams.builder() // 开始构建ImportProcessorParams
            .transactionMode(TransactionMode.SINGLE_CRUD) // 设置事务模式为SINGLE_CRUD（单一CRUD操作，不使用事务）
            .importOptions(importOptions) // 设置导入选项配置
            .dao(dao) // 设置ScalarDB DAO对象
            .distributedTransactionManager(distributedTransactionManager) // 设置分布式事务管理器
            .tableColumnDataTypes(tableColumnDataTypes) // 设置表列数据类型信息
            .tableMetadataByTableName(tableMetadataByTableName) // 设置表元数据映射
            .build(); // 完成ImportProcessorParams的构建
    jsonImportProcessor = new JsonImportProcessor(params); // 创建JsonImportProcessor实例，传入构建好的参数
    Assertions.assertDoesNotThrow( // 断言执行过程不会抛出异常
        () -> { // 使用lambda表达式执行测试逻辑
          jsonImportProcessor.process(5, 1, UnitTestUtils.getJsonReader()); // 调用process方法处理JSON数据，参数为数据块大小5、数据块索引1、JSON读取器
        }); // 结束lambda表达式和断言
  }

  @Test // 标记为测试方法，测试使用Consensus Commit事务模式进行JSON导入处理
  void test_importProcessWithConsensusCommit() { // 测试方法，验证在CONSENSUS_COMMIT事务模式下，JsonImportProcessor能够正确处理JSON数据导入
    params = // 使用Builder模式构建ImportProcessorParams参数对象
        ImportProcessorParams.builder() // 开始构建ImportProcessorParams
            .transactionMode(TransactionMode.CONSENSUS_COMMIT) // 设置事务模式为CONSENSUS_COMMIT（使用ScalarDB的共识提交协议）
            .importOptions(importOptions) // 设置导入选项配置
            .dao(dao) // 设置ScalarDB DAO对象
            .distributedTransactionManager(distributedTransactionManager) // 设置分布式事务管理器
            .tableColumnDataTypes(tableColumnDataTypes) // 设置表列数据类型信息
            .tableMetadataByTableName(tableMetadataByTableName) // 设置表元数据映射
            .build(); // 完成ImportProcessorParams的构建
    jsonImportProcessor = new JsonImportProcessor(params); // 创建JsonImportProcessor实例，传入构建好的参数
    Assertions.assertDoesNotThrow( // 断言执行过程不会抛出异常
        () -> { // 使用lambda表达式执行测试逻辑
          jsonImportProcessor.process(5, 1, UnitTestUtils.getJsonReader()); // 调用process方法处理JSON数据，参数为数据块大小5、数据块索引1、JSON读取器
        }); // 结束lambda表达式和断言
  }
} // 类定义结束