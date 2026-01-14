package com.scalar.db.storage.jdbc; // 包声明：定义JDBC存储模块的操作检查器测试类所在的包路径

import static org.mockito.ArgumentMatchers.any; // 静态导入：导入Mockito的any匹配器，用于匹配任意参数
import static org.mockito.Mockito.doThrow; // 静态导入：导入Mockito的doThrow方法，用于设置mock对象抛出异常
import static org.mockito.Mockito.mock; // 静态导入：导入Mockito的mock方法，用于创建mock对象
import static org.mockito.Mockito.verify; // 静态导入：导入Mockito的verify方法，用于验证mock对象的方法调用
import static org.mockito.Mockito.when; // 静态导入：导入Mockito的when方法，用于设置mock对象的行为

import com.google.common.collect.Sets; // 导入Guava的Sets工具类，用于创建集合
import com.scalar.db.api.ScanAll; // 导入ScalarDB的ScanAll接口，表示全表扫描操作
import com.scalar.db.api.Selection; // 导入ScalarDB的Selection接口，表示选择条件
import com.scalar.db.api.Selection.Conjunction; // 导入Selection的Conjunction内部类，表示AND条件组合
import com.scalar.db.api.TableMetadata; // 导入ScalarDB的TableMetadata接口，表示表元数据
import com.scalar.db.common.StorageInfoProvider; // 导入公共的StorageInfoProvider接口，提供存储信息
import com.scalar.db.common.TableMetadataManager; // 导入公共的TableMetadataManager接口，管理表元数据
import com.scalar.db.config.DatabaseConfig; // 导入ScalarDB的DatabaseConfig类，表示数据库配置
import java.util.Collections; // 导入Java的Collections工具类，用于创建空集合
import java.util.Set; // 导入Java的Set接口，表示集合类型
import org.assertj.core.api.Assertions; // 导入AssertJ的Assertions类，用于断言
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记在每个测试方法前执行的方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于自动创建mock对象
import org.mockito.MockitoAnnotations; // 导入Mockito的MockitoAnnotations类，用于初始化mock对象

public class JdbcOperationCheckerTest { // 测试类：用于测试JdbcOperationChecker类的功能，验证JDBC操作检查器的行为

  @Mock private DatabaseConfig databaseConfig; // Mock对象：模拟数据库配置对象，用于测试
  @Mock private TableMetadataManager tableMetadataManager; // Mock对象：模拟表元数据管理器，用于测试
  @Mock private StorageInfoProvider storageInfoProvider; // Mock对象：模拟存储信息提供者，用于测试
  @Mock private RdbEngineStrategy rdbEngine; // Mock对象：模拟关系型数据库引擎策略，用于测试不同数据库的特定检查
  @Mock private ScanAll scanAll; // Mock对象：模拟全表扫描操作，用于测试
  @Mock private Selection selection; // Mock对象：模拟选择条件，用于测试
  @Mock private TableMetadata tableMetadata; // Mock对象：模拟表元数据，用于测试
  private JdbcOperationChecker operationChecker; // 待测试对象：JdbcOperationChecker实例，用于执行操作检查

  @BeforeEach // 测试前置方法：在每个测试方法执行前自动调用，初始化测试环境
  public void setUp() throws Exception { // 设置方法：初始化mock对象和待测试对象
    MockitoAnnotations.openMocks(this).close(); // 初始化所有@Mock注解的字段，创建mock对象

    operationChecker = // 创建待测试对象：实例化JdbcOperationChecker
        new JdbcOperationChecker( // 构造函数调用：传入必要的依赖对象
            databaseConfig, tableMetadataManager, storageInfoProvider, rdbEngine); // 传入数据库配置、表元数据管理器、存储信息提供者和数据库引擎策略
  }

  @Test // 测试方法注解：标记这是一个测试方法
  public void checkOrderingsForScanAll_ShouldInvokeAdditionalCheckOnRdbEngine() { // 测试方法：验证checkOrderingsForScanAll方法是否正确调用RdbEngine的额外检查
    // Arrange // 准备阶段：设置测试数据和mock对象行为
    // Act // 执行阶段：调用待测试方法
    operationChecker.checkOrderingsForScanAll(scanAll, tableMetadata); // 调用待测试方法：检查ScanAll操作的排序

    // Assert // 断言阶段：验证方法调用是否符合预期
    verify(rdbEngine) // 验证mock对象的调用：确认rdbEngine的方法被调用
        .throwIfCrossPartitionScanOrderingOnBlobColumnNotSupported(scanAll, tableMetadata); // 验证调用了检查跨分区扫描排序是否支持BLOB列的方法
  }

  @Test // 测试方法注解：标记这是一个测试方法
  public void checkOrderingsForScanAll_WhenAdditionalCheckThrows_ShouldPropagateException() { // 测试方法：验证当额外检查抛出异常时，异常是否正确传播
    // Arrange // 准备阶段：设置测试数据和mock对象行为
    Exception exception = new RuntimeException(); // 创建测试异常：用于模拟rdbEngine抛出的异常
    doThrow(exception) // 设置mock对象行为：当调用方法时抛出异常
        .when(rdbEngine) // 指定mock对象：rdbEngine
        .throwIfCrossPartitionScanOrderingOnBlobColumnNotSupported( // 指定要模拟的方法：检查跨分区扫描排序是否支持BLOB列
            any(ScanAll.class), any(TableMetadata.class)); // 方法参数：匹配任意ScanAll和TableMetadata对象

    // Act // 执行阶段：调用待测试方法并验证异常
    Assertions.assertThatThrownBy( // 断言：验证是否抛出异常
            () -> operationChecker.checkOrderingsForScanAll(scanAll, tableMetadata)) // Lambda表达式：执行待测试方法
        .isEqualTo(exception); // 断言：验证抛出的异常与预期的异常相同

    // Assert // 断言阶段：验证方法调用是否符合预期
    verify(rdbEngine) // 验证mock对象的调用：确认rdbEngine的方法被调用
        .throwIfCrossPartitionScanOrderingOnBlobColumnNotSupported(scanAll, tableMetadata); // 验证调用了检查跨分区扫描排序是否支持BLOB列的方法
  }

  @Test // 测试方法注解：标记这是一个测试方法
  public void checkConjunctions_ShouldInvokeAdditionalCheckOnRdbEngine() { // 测试方法：验证checkConjunctions方法是否正确调用RdbEngine的额外检查
    // Arrange // 准备阶段：设置测试数据和mock对象行为
    // Act // 执行阶段：创建测试数据并调用待测试方法
    Conjunction conjunction1 = mock(Conjunction.class); // 创建mock对象：第一个AND条件组合
    Conjunction conjunction2 = mock(Conjunction.class); // 创建mock对象：第二个AND条件组合
    Set<Conjunction> conjunctions = Sets.newHashSet(conjunction1, conjunction2); // 创建集合：包含两个AND条件组合的Set集合
    when(selection.getConjunctions()).thenReturn(conjunctions); // 设置mock对象行为：当调用getConjunctions方法时返回测试集合
    operationChecker.checkConjunctions(selection, tableMetadata); // 调用待测试方法：检查Selection的AND条件组合

    // Assert // 断言阶段：验证方法调用是否符合预期
    verify(rdbEngine).throwIfConjunctionsColumnNotSupported(conjunctions, tableMetadata); // 验证调用了检查AND条件组合列是否支持的方法
  }

  @Test // 测试方法注解：标记这是一个测试方法
  public void checkConjunctions_WhenAdditionalCheckThrows_ShouldPropagateException() { // 测试方法：验证当额外检查抛出异常时，异常是否正确传播
    // Arrange // 准备阶段：设置测试数据和mock对象行为
    Exception exception = new RuntimeException(); // 创建测试异常：用于模拟rdbEngine抛出的异常
    doThrow(exception) // 设置mock对象行为：当调用方法时抛出异常
        .when(rdbEngine) // 指定mock对象：rdbEngine
        .throwIfConjunctionsColumnNotSupported(any(), any(TableMetadata.class)); // 指定要模拟的方法：检查AND条件组合列是否支持
    Set<Conjunction> conjunctions = Collections.emptySet(); // 创建空集合：用于测试
    when(selection.getConjunctions()).thenReturn(conjunctions); // 设置mock对象行为：当调用getConjunctions方法时返回空集合

    // Act // 执行阶段：调用待测试方法并验证异常
    Assertions.assertThatThrownBy( // 断言：验证是否抛出异常
            () -> operationChecker.checkConjunctions(selection, tableMetadata)) // Lambda表达式：执行待测试方法
        .isEqualTo(exception); // 断言：验证抛出的异常与预期的异常相同

    // Assert // 断言阶段：验证方法调用是否符合预期
    verify(rdbEngine).throwIfConjunctionsColumnNotSupported(conjunctions, tableMetadata); // 验证调用了检查AND条件组合列是否支持的方法
  }
} // 类结束：JdbcOperationCheckerTest类定义结束
