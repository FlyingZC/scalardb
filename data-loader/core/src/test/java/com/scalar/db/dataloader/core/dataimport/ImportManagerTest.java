package com.scalar.db.dataloader.core.dataimport; // 定义包名，指定该测试类所属的包路径

import static org.junit.jupiter.api.Assertions.assertEquals; // 导入JUnit5的静态断言方法，用于验证两个值是否相等
import static org.junit.jupiter.api.Assertions.assertThrows; // 导入JUnit5的静态断言方法，用于验证执行代码是否抛出指定异常
import static org.junit.jupiter.api.Assertions.assertTrue; // 导入JUnit5的静态断言方法，用于验证条件是否为真
import static org.mockito.Mockito.doThrow; // 导入Mockito的静态方法，用于模拟对象方法抛出异常
import static org.mockito.Mockito.mock; // 导入Mockito的静态方法，用于创建模拟对象
import static org.mockito.Mockito.verify; // 导入Mockito的静态方法，用于验证模拟对象的方法是否被调用

import com.scalar.db.api.DistributedTransactionManager; // 导入ScalarDB的分布式事务管理器接口
import com.scalar.db.api.TableMetadata; // 导入ScalarDB的表元数据类
import com.scalar.db.dataloader.core.TransactionMode; // 导入数据加载器的事务模式枚举
import com.scalar.db.dataloader.core.dataimport.processor.ImportProcessorFactory; // 导入导入处理器工厂接口
import java.io.BufferedReader; // 导入Java IO的缓冲读取器类，用于读取文本数据
import java.util.HashMap; // 导入Java集合框架的哈希映射类
import java.util.Map; // 导入Java集合框架的映射接口
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，在每个测试方法执行前运行
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法

public class ImportManagerTest { // 定义ImportManager的单元测试类，用于测试ImportManager的核心功能

  private ImportManager importManager; // 声明被测试的ImportManager实例，用于执行数据导入管理
  private ImportEventListener listener1; // 声明第一个导入事件监听器模拟对象，用于监听导入事件
  private ImportEventListener listener2; // 声明第二个导入事件监听器模拟对象，用于测试多个监听器场景
  private DistributedTransactionManager distributedTransactionManager; // 声明分布式事务管理器模拟对象，用于管理导入过程中的事务

  @BeforeEach // JUnit5注解，标记该方法在每个测试方法执行前运行，用于初始化测试环境
  void setUp() { // 测试前置方法，用于初始化所有测试所需的模拟对象和被测试对象
    Map<String, TableMetadata> tableMetadata = new HashMap<>(); // 创建空的表元数据映射，用于存储表的元数据信息
    BufferedReader reader = mock(BufferedReader.class); // 创建BufferedReader的模拟对象，用于模拟数据源读取
    ImportOptions options = mock(ImportOptions.class); // 创建ImportOptions的模拟对象，用于配置导入选项
    ImportProcessorFactory processorFactory = mock(ImportProcessorFactory.class); // 创建导入处理器工厂的模拟对象，用于创建导入处理器

    listener1 = mock(ImportEventListener.class); // 创建第一个事件监听器的模拟对象
    listener2 = mock(ImportEventListener.class); // 创建第二个事件监听器的模拟对象
    distributedTransactionManager = mock(DistributedTransactionManager.class); // 创建分布式事务管理器的模拟对象

    importManager = // 实例化ImportManager对象，传入必要的依赖项
        new ImportManager( // 调用ImportManager构造函数
            tableMetadata, // 传入表元数据映射
            reader, // 传入数据源读取器
            options, // 传入导入配置选项
            processorFactory, // 传入导入处理器工厂
            TransactionMode.SINGLE_CRUD, // 指定事务模式为单次CRUD操作模式
            distributedTransactionManager); // 传入分布式事务管理器
    importManager.addListener(listener1); // 向ImportManager注册第一个事件监听器
    importManager.addListener(listener2); // 向ImportManager注册第二个事件监听器
  } // setUp方法结束

  @Test // JUnit5注解，标记该方法为测试方法
  void onAllDataChunksCompleted_shouldNotifyListenersAndCloseStorage() { // 测试方法：验证当所有数据块完成时，通知所有监听器并关闭存储
    importManager.onAllDataChunksCompleted(); // 调用ImportManager的方法，模拟所有数据块导入完成的场景

    verify(listener1).onAllDataChunksCompleted(); // 验证第一个监听器的完成回调方法被调用
    verify(listener2).onAllDataChunksCompleted(); // 验证第二个监听器的完成回调方法被调用
    verify(distributedTransactionManager).close(); // 验证分布式事务管理器的关闭方法被调用
  } // 测试方法结束

  @Test // JUnit5注解，标记该方法为测试方法
  void onAllDataChunksCompleted_shouldAggregateListenerExceptionAndStillCloseResources() { // 测试方法：验证监听器异常被聚合，但资源仍被关闭
    doThrow(new RuntimeException("Listener1 failed")).when(listener1).onAllDataChunksCompleted(); // 配置第一个监听器在完成回调时抛出运行时异常

    RuntimeException thrown = // 声明运行时异常变量，用于捕获抛出的异常
        assertThrows(RuntimeException.class, () -> importManager.onAllDataChunksCompleted()); // 执行导入管理器的完成方法，断言抛出运行时异常

    assertTrue(thrown.getMessage().contains("Error during completion")); // 验证异常消息包含"Error during completion"文本
    assertEquals("Listener1 failed", thrown.getCause().getMessage()); // 验证异常的根本原因是"Listener1 failed"
    verify(distributedTransactionManager).close(); // 验证即使监听器抛出异常，分布式事务管理器仍被正确关闭
  } // 测试方法结束

  @Test // JUnit5注解，标记该方法为测试方法
  void closeResources_shouldCloseTransactionManagerIfStorageIsNull() { // 测试方法：验证当存储为空时，关闭事务管理器
    ImportManager managerWithTx = // 声明并创建使用共识提交事务模式的ImportManager实例
        new ImportManager( // 调用ImportManager构造函数
            new HashMap<>(), // 传入空的表元数据映射
            mock(BufferedReader.class), // 传入模拟的BufferedReader对象
            mock(ImportOptions.class), // 传入模拟的ImportOptions对象
            mock(ImportProcessorFactory.class), // 传入模拟的ImportProcessorFactory对象
            TransactionMode.CONSENSUS_COMMIT, // 指定事务模式为共识提交模式
            distributedTransactionManager); // 传入分布式事务管理器

    managerWithTx.closeResources(); // 调用ImportManager的资源关闭方法
    verify(distributedTransactionManager).close(); // 验证分布式事务管理器的关闭方法被调用
  } // 测试方法结束

  @Test // JUnit5注解，标记该方法为测试方法
  void closeResources_shouldThrowIfResourceCloseFails() { // 测试方法：验证资源关闭失败时抛出异常
    doThrow(new RuntimeException("Close failed")).when(distributedTransactionManager).close(); // 配置事务管理器在关闭时抛出运行时异常

    RuntimeException ex = // 声明运行时异常变量，用于捕获抛出的异常
        assertThrows(RuntimeException.class, () -> importManager.closeResources()); // 执行导入管理器的资源关闭方法，断言抛出运行时异常

    assertEquals("Failed to close the resource", ex.getMessage()); // 验证异常消息为"Failed to close the resource"
    assertEquals("Close failed", ex.getCause().getMessage()); // 验证异常的根本原因是"Close failed"
  } // 测试方法结束
} // ImportManagerTest类定义结束