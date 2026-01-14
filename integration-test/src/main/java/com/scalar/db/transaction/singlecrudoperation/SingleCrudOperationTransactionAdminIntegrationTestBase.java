package com.scalar.db.transaction.singlecrudoperation; // 单次CRUD操作事务管理器集成测试基础类包声明

import com.google.common.util.concurrent.Uninterruptibles; // 导入Guava工具类，用于不可中断的线程休眠操作
import com.scalar.db.api.DistributedTransactionAdminIntegrationTestBase; // 导入分布式事务管理器集成测试基类
import com.scalar.db.api.DistributedTransactionManager; // 导入分布式事务管理器接口
import com.scalar.db.api.Insert; // 导入插入操作接口
import com.scalar.db.api.Result; // 导入查询结果接口
import com.scalar.db.api.Scan; // 导入扫描操作接口
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类
import com.scalar.db.exception.transaction.TransactionException; // 导入事务异常类
import com.scalar.db.util.AdminTestUtils; // 导入管理测试工具类
import java.util.List; // 导入Java集合框架List接口
import java.util.Properties; // 导入Java属性类，用于配置管理
import java.util.concurrent.TimeUnit; // 导入并发时间单位枚举
import org.junit.jupiter.api.Disabled; // 导入JUnit5禁用测试注解
import org.junit.jupiter.api.Test; // 导入JUnit5测试注解

public abstract class SingleCrudOperationTransactionAdminIntegrationTestBase // 单次CRUD操作事务管理器集成测试抽象基类，用于测试单次CRUD操作事务管理器的管理功能，继承自分布式事务管理器集成测试基类
    extends DistributedTransactionAdminIntegrationTestBase { // 继承分布式事务管理器集成测试基类，复用通用测试逻辑

  @Override // 覆盖父类方法，提供单次CRUD操作事务管理器特有的测试名称
  protected String getTestName() { // 获取测试名称方法，用于标识当前测试类型
    return "tx_admin_sco"; // 返回单次CRUD操作事务管理器管理测试的标识名称
  }

  @Override // 覆盖父类方法，配置单次CRUD操作事务管理器特有的属性
  protected final Properties getProperties(String testName) { // 获取测试属性配置方法，用于构建测试所需的数据库配置
    Properties properties = new Properties(); // 创建新的属性对象，用于存储配置信息
    properties.putAll(getProps(testName)); // 将测试名称对应的属性配置复制到属性对象中
    properties.putIfAbsent( // 如果属性对象中不存在事务管理器配置，则添加默认配置
        DatabaseConfig.TRANSACTION_MANAGER, // 设置事务管理器配置键
        SingleCrudOperationTransactionConfig.TRANSACTION_MANAGER_NAME); // 设置为单次CRUD操作事务管理器的名称
    return properties; // 返回配置完成的属性对象
  }

  protected abstract Properties getProps(String testName); // 抽象方法，由子类实现，获取特定测试名称的属性配置

  // Disable several tests for the coordinator tables since single CRUD transactions don't have
  // coordinator tables // 禁用协调器表相关测试，因为单次CRUD操作事务不使用协调器表
  @Disabled("Single CRUD operation transactions don't have Coordinator tables") // 禁用测试注解，说明单次CRUD操作事务不使用协调器表
  @Test // 测试注解，标识测试方法
  @Override // 覆盖父类方法
  public void createCoordinatorTables_ShouldCreateCoordinatorTablesCorrectly() // 测试创建协调器表方法，被禁用因为单次CRUD操作事务不需要协调器表
      throws ExecutionException { // 声明可能抛出存储执行异常
    super.createCoordinatorTables_ShouldCreateCoordinatorTablesCorrectly(); // 调用父类的创建协调器表测试方法
  }

  @Disabled("Single CRUD operation transactions don't have Coordinator tables") // 禁用测试注解，说明单次CRUD操作事务不使用协调器表
  @Test // 测试注解，标识测试方法
  @Override // 覆盖父类方法
  public void // 测试协调器表已存在时创建协调器表应抛出非法参数异常的方法，被禁用因为单次CRUD操作事务不需要协调器表
      createCoordinatorTables_CoordinatorTablesAlreadyExist_ShouldThrowIllegalArgumentException() { // 方法签名，测试协调器表已存在时的异常处理
    super // 调用父类的测试方法
        .createCoordinatorTables_CoordinatorTablesAlreadyExist_ShouldThrowIllegalArgumentException(); // 执行父类的协调器表已存在异常测试
  }

  @Disabled("Single CRUD operation transactions don't have Coordinator tables") // 禁用测试注解，说明单次CRUD操作事务不使用协调器表
  @Test // 测试注解，标识测试方法
  @Override // 覆盖父类方法
  public void // 测试使用IF_NOT_EXISTS选项创建协调器表时表已存在不应抛出任何异常的方法，被禁用因为单次CRUD操作事务不需要协调器表
      createCoordinatorTables_IfNotExist_CoordinatorTablesAlreadyExist_ShouldNotThrowAnyException() { // 方法签名，测试IF_NOT_EXISTS选项的行为
    super // 调用父类的测试方法
        .createCoordinatorTables_IfNotExist_CoordinatorTablesAlreadyExist_ShouldNotThrowAnyException(); // 执行父类的IF_NOT_EXISTS选项测试
  }

  @Disabled("Single CRUD operation transactions don't have Coordinator tables") // 禁用测试注解，说明单次CRUD操作事务不使用协调器表
  @Test // 测试注解，标识测试方法
  @Override // 覆盖父类方法
  public void dropCoordinatorTables_ShouldDropCoordinatorTablesCorrectly() // 测试删除协调器表方法，被禁用因为单次CRUD操作事务不需要协调器表
      throws ExecutionException { // 声明可能抛出存储执行异常
    super.dropCoordinatorTables_ShouldDropCoordinatorTablesCorrectly(); // 调用父类的删除协调器表测试方法
  }

  @Disabled("Single CRUD operation transactions don't have Coordinator tables") // 禁用测试注解，说明单次CRUD操作事务不使用协调器表
  @Test // 测试注解，标识测试方法
  @Override // 覆盖父类方法
  public void // 测试协调器表不存在时删除协调器表应抛出非法参数异常的方法，被禁用因为单次CRUD操作事务不需要协调器表
      dropCoordinatorTables_CoordinatorTablesDoNotExist_ShouldThrowIllegalArgumentException() // 方法签名，测试协调器表不存在时的异常处理
          throws ExecutionException { // 声明可能抛出存储执行异常
    super.dropCoordinatorTables_CoordinatorTablesDoNotExist_ShouldThrowIllegalArgumentException(); // 执行父类的协调器表不存在异常测试
  }

  @Disabled("Single CRUD operation transactions don't have Coordinator tables") // 禁用测试注解，说明单次CRUD操作事务不使用协调器表
  @Test // 测试注解，标识测试方法
  @Override // 覆盖父类方法
  public void dropCoordinatorTables_IfExist_CoordinatorTablesDoNotExist_ShouldNotThrowAnyException() // 测试使用IF_EXISTS选项删除协调器表时表不存在不应抛出任何异常的方法，被禁用因为单次CRUD操作事务不需要协调器表
      throws ExecutionException { // 声明可能抛出存储执行异常
    super.dropCoordinatorTables_IfExist_CoordinatorTablesDoNotExist_ShouldNotThrowAnyException(); // 执行父类的IF_EXISTS选项测试
  }

  @Test // 测试注解，标识测试方法
  @Disabled("This case is not tested for single CRUD operation transactions") // 禁用测试注解，说明此测试用例不适用于单次CRUD操作事务
  @Override // 覆盖父类方法
  public void // 测试元数据表存在但命名空间表不存在时应创建命名空间表并导入现有命名空间的方法，被禁用因为单次CRUD操作事务不测试此场景
      upgrade_WhenMetadataTableExistsButNotNamespacesTable_ShouldCreateNamespacesTableAndImportExistingNamespaces() {} // 空方法体，直接返回，不执行任何操作

  @Override // 覆盖父类方法
  protected AdminTestUtils getAdminTestUtils(String testName) { // 获取管理测试工具方法，用于测试管理功能
    throw new UnsupportedOperationException(); // 抛出不支持操作异常，因为单次CRUD操作事务不需要此工具
  }

  @Override // 覆盖父类方法
  protected void transactionalInsert(Insert insert) throws TransactionException { // 事务性插入方法，使用单次CRUD操作事务管理器执行插入操作
    // Wait for cache expiry // 等待缓存过期，确保使用最新的元数据配置
    Uninterruptibles.sleepUninterruptibly(1, TimeUnit.SECONDS); // 不可中断地休眠1秒，等待缓存过期

    try (DistributedTransactionManager manager = transactionFactory.getTransactionManager()) { // 使用try-with-resources获取分布式事务管理器实例，确保资源正确释放
      manager.insert(insert); // 使用事务管理器执行插入操作
    } // 自动关闭事务管理器，释放资源
  }

  @Override // 覆盖父类方法
  protected List<Result> transactionalScan(Scan scan) throws TransactionException { // 事务性扫描方法，使用单次CRUD操作事务管理器执行扫描操作
    // Wait for cache expiry // 等待缓存过期，确保使用最新的元数据配置
    Uninterruptibles.sleepUninterruptibly(1, TimeUnit.SECONDS); // 不可中断地休眠1秒，等待缓存过期

    try (DistributedTransactionManager manager = transactionFactory.getTransactionManager()) { // 使用try-with-resources获取分布式事务管理器实例，确保资源正确释放
      return manager.scan(scan); // 使用事务管理器执行扫描操作，返回结果列表
    } // 自动关闭事务管理器，释放资源
  }
} // 类定义结束