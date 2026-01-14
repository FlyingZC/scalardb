package com.scalar.db.transaction.singlecrudoperation; // 定义测试类所在的包路径，属于单次CRUD操作事务模块

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于编写测试断言
import static org.mockito.Mockito.mock; // 导入Mockito的mock静态方法，用于创建模拟对象
import static org.mockito.Mockito.when; // 导入Mockito的when静态方法，用于设置模拟对象的行为

import com.scalar.db.common.DecoratedDistributedTransactionManager; // 导入装饰器模式的事务管理器类，用于包装原始事务管理器
import com.scalar.db.transaction.consensuscommit.ConsensusCommitManager; // 导入基于共识提交算法的事务管理器类
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，用于标记测试方法

public class SingleCrudOperationTransactionUtilsTest { // 测试类：用于测试SingleCrudOperationTransactionUtils工具类的功能，验证事务管理器类型判断逻辑

  @Test // 标记这是一个测试方法
  public void
      isSingleCrudOperationTransactionManager_SingleCrudOperationTransactionManagerGiven_ShouldReturnTrue() { // 测试方法：验证当传入SingleCrudOperationTransactionManager时，isSingleCrudOperationTransactionManager方法应返回true
    // Arrange // 准备阶段：测试数据和对象的初始化

    // Act // 执行阶段：调用被测试的方法
    boolean result = // 声明布尔变量result，用于存储方法调用的返回值
        SingleCrudOperationTransactionUtils.isSingleCrudOperationTransactionManager( // 调用工具类的静态方法判断是否为单次CRUD操作事务管理器
            mock(SingleCrudOperationTransactionManager.class)); // 创建SingleCrudOperationTransactionManager的模拟对象作为参数

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(result).isTrue(); // 使用AssertJ断言验证result的值为true
  } // 测试方法结束

  @Test // 标记这是一个测试方法
  public void
      isSingleCrudOperationTransactionManager_ConsensusCommitManagerGiven_ShouldReturnFalse() { // 测试方法：验证当传入ConsensusCommitManager时，isSingleCrudOperationTransactionManager方法应返回false
    // Arrange // 准备阶段：测试数据和对象的初始化

    // Act // 执行阶段：调用被测试的方法
    boolean result = // 声明布尔变量result，用于存储方法调用的返回值
        SingleCrudOperationTransactionUtils.isSingleCrudOperationTransactionManager( // 调用工具类的静态方法判断是否为单次CRUD操作事务管理器
            mock(ConsensusCommitManager.class)); // 创建ConsensusCommitManager的模拟对象作为参数

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(result).isFalse(); // 使用AssertJ断言验证result的值为false
  } // 测试方法结束

  @Test // 标记这是一个测试方法
  public void
      isSingleCrudOperationTransactionManager_DecoratedDistributedTransactionManagerWrappingSingleCrudOperationTransactionManagerGiven_ShouldReturnTrue() { // 测试方法：验证当传入包装了SingleCrudOperationTransactionManager的DecoratedDistributedTransactionManager时，应返回true
    // Arrange // 准备阶段：测试数据和对象的初始化
    DecoratedDistributedTransactionManager decoratedTransactionManager = // 声明装饰器事务管理器变量
        mock(DecoratedDistributedTransactionManager.class); // 创建DecoratedDistributedTransactionManager的模拟对象
    when(decoratedTransactionManager.getOriginalTransactionManager()) // 使用Mockito设置模拟对象的行为：当调用getOriginalTransactionManager方法时
        .thenReturn(mock(SingleCrudOperationTransactionManager.class)); // 返回SingleCrudOperationTransactionManager的模拟对象

    // Act // 执行阶段：调用被测试的方法
    boolean result = // 声明布尔变量result，用于存储方法调用的返回值
        SingleCrudOperationTransactionUtils.isSingleCrudOperationTransactionManager( // 调用工具类的静态方法判断是否为单次CRUD操作事务管理器
            decoratedTransactionManager); // 传入装饰器事务管理器作为参数

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(result).isTrue(); // 使用AssertJ断言验证result的值为true
  } // 测试方法结束

  @Test // 标记这是一个测试方法
  public void
      isSingleCrudOperationTransactionManager_DecoratedDistributedTransactionManagerWrappingConsensusCommitManagerGiven_ShouldReturnFalse() { // 测试方法：验证当传入包装了ConsensusCommitManager的DecoratedDistributedTransactionManager时，应返回false
    // Arrange // 准备阶段：测试数据和对象的初始化
    DecoratedDistributedTransactionManager decoratedTransactionManager = // 声明装饰器事务管理器变量
        mock(DecoratedDistributedTransactionManager.class); // 创建DecoratedDistributedTransactionManager的模拟对象
    when(decoratedTransactionManager.getOriginalTransactionManager()) // 使用Mockito设置模拟对象的行为：当调用getOriginalTransactionManager方法时
        .thenReturn(mock(ConsensusCommitManager.class)); // 返回ConsensusCommitManager的模拟对象

    // Act // 执行阶段：调用被测试的方法
    boolean result = // 声明布尔变量result，用于存储方法调用的返回值
        SingleCrudOperationTransactionUtils.isSingleCrudOperationTransactionManager( // 调用工具类的静态方法判断是否为单次CRUD操作事务管理器
            decoratedTransactionManager); // 传入装饰器事务管理器作为参数

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(result).isFalse(); // 使用AssertJ断言验证result的值为false
  } // 测试方法结束
} // 测试类结束
