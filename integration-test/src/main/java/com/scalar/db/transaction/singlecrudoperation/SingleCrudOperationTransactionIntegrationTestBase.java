package com.scalar.db.transaction.singlecrudoperation; // 单CRUD操作事务包，包含单次CRUD操作事务的实现和测试

import com.scalar.db.api.DistributedTransactionIntegrationTestBase; // 导入分布式事务集成测试基类
import com.scalar.db.api.Insert; // 导入插入操作接口
import com.scalar.db.api.InsertBuilder; // 导入插入操作构建器
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类
import com.scalar.db.exception.transaction.TransactionException; // 导入事务异常类
import com.scalar.db.io.Key; // 导入键类
import java.util.Properties; // 导入Java属性类
import org.junit.jupiter.api.Disabled; // 导入JUnit5的禁用测试注解
import org.junit.jupiter.api.Test; // 导入JUnit5的测试注解
import org.junit.jupiter.params.ParameterizedTest; // 导入JUnit5的参数化测试注解
import org.junit.jupiter.params.provider.EnumSource; // 导入JUnit5的枚举源提供器

public abstract class SingleCrudOperationTransactionIntegrationTestBase // 单CRUD操作事务集成测试基类，用于测试单次CRUD操作事务的各种场景
    extends DistributedTransactionIntegrationTestBase { // 继承分布式事务集成测试基类，复用测试框架

  @Override // 重写父类方法，获取测试名称
  protected String getTestName() { // 获取测试名称方法，返回单CRUD操作事务的测试标识
    return "tx_sco"; // 返回测试名称标识符，用于区分不同类型的事务测试
  }

  @Override // 重写父类方法，获取数据库配置属性
  protected final Properties getProperties(String testName) { // 获取属性配置方法，final表示不可被子类重写
    Properties properties = new Properties(); // 创建属性对象，用于存储数据库配置
    properties.putAll(getProps(testName)); // 将子类提供的测试属性全部添加到配置中
    properties.putIfAbsent( // 如果属性不存在则添加，确保事务管理器配置正确
        DatabaseConfig.TRANSACTION_MANAGER, // 配置事务管理器键名
        SingleCrudOperationTransactionConfig.TRANSACTION_MANAGER_NAME); // 设置为单CRUD操作事务管理器名称
    return properties; // 返回配置好的属性对象
  }

  protected abstract Properties getProps(String testName); // 抽象方法，由子类实现，返回测试所需的属性配置

  @Override // 重写父类方法，填充测试数据
  protected void populateRecords() throws TransactionException { // 填充记录方法，用于初始化测试数据
    for (int i = 0; i < NUM_ACCOUNTS; i++) { // 外层循环，遍历所有账户ID
      for (int j = 0; j < NUM_TYPES; j++) { // 内层循环，遍历所有账户类型
        Key partitionKey = Key.ofInt(ACCOUNT_ID, i); // 创建分区键，使用账户ID作为分区键
        Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, j); // 创建聚类键，使用账户类型作为聚类键
        InsertBuilder.Buildable insert = // 创建插入操作构建器
            Insert.newBuilder() // 使用构建器模式创建插入操作
                .namespace(namespace) // 设置命名空间
                .table(TABLE) // 设置表名
                .partitionKey(partitionKey) // 设置分区键
                .clusteringKey(clusteringKey); // 设置聚类键
        prepareNonKeyColumns(i, j).forEach(insert::value); // 准备非键列的值并添加到插入操作中
        manager.insert(insert.build()); // 执行插入操作，将记录写入数据库
      }
    }
  }

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试，因为单CRUD操作事务不支持显式开始事务
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void get_GetGivenForCommittedRecord_ShouldReturnRecord() {} // 空实现，因为单CRUD操作事务不支持此场景

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void get_GetGivenForCommittedRecord_InReadOnlyMode_ShouldReturnRecord() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void get_GetWithProjectionGivenForCommittedRecord_ShouldReturnRecord() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void get_GetWithMatchedConjunctionsGivenForCommittedRecord_ShouldReturnRecord() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void get_GetWithUnmatchedConjunctionsGivenForCommittedRecord_ShouldReturnEmpty() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @ParameterizedTest // 参数化测试注解
  @EnumSource(ScanType.class) // 使用ScanType枚举作为参数源
  public void scanOrGetScanner_ScanGivenForCommittedRecord_ShouldReturnRecords(ScanType scanType) {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @ParameterizedTest // 参数化测试注解
  @EnumSource(ScanType.class) // 使用ScanType枚举作为参数源
  public void scanOrGetScanner_ScanGivenForCommittedRecord_InReadOnlyMode_ShouldReturnRecords(
      ScanType scanType) {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @ParameterizedTest // 参数化测试注解
  @EnumSource(ScanType.class) // 使用ScanType枚举作为参数源
  public void scanOrGetScanner_ScanWithProjectionsGivenForCommittedRecord_ShouldReturnRecords(
      ScanType scanType) {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @ParameterizedTest // 参数化测试注解
  @EnumSource(ScanType.class) // 使用ScanType枚举作为参数源
  public void scanOrGetScanner_ScanWithOrderingGivenForCommittedRecord_ShouldReturnRecords(
      ScanType scanType) {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @ParameterizedTest // 参数化测试注解
  @EnumSource(ScanType.class) // 使用ScanType枚举作为参数源
  public void scanOrGetScanner_ScanWithLimitGivenForCommittedRecord_ShouldReturnRecords(
      ScanType scanType) {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void get_GetGivenForNonExisting_ShouldReturnEmpty() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @ParameterizedTest // 参数化测试注解
  @EnumSource(ScanType.class) // 使用ScanType枚举作为参数源
  public void scanOrGetScanner_ScanGivenForNonExisting_ShouldReturnEmpty(ScanType scanType) {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void get_GetGivenForIndexColumn_ShouldReturnRecords() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @ParameterizedTest // 参数化测试注解
  @EnumSource(ScanType.class) // 使用ScanType枚举作为参数源
  public void scanOrGetScanner_ScanGivenForIndexColumn_ShouldReturnRecords(ScanType scanType) {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @ParameterizedTest // 参数化测试注解
  @EnumSource(ScanType.class) // 使用ScanType枚举作为参数源
  public void scanOrGetScanner_ScanAllGivenForCommittedRecord_ShouldReturnRecords(
      ScanType scanType) {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @ParameterizedTest // 参数化测试注解
  @EnumSource(ScanType.class) // 使用ScanType枚举作为参数源
  public void scanOrGetScanner_ScanAllGivenWithLimit_ShouldReturnLimitedAmountOfRecords(
      ScanType scanType) {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @ParameterizedTest // 参数化测试注解
  @EnumSource(ScanType.class) // 使用ScanType枚举作为参数源
  public void scanOrGetScanner_ScanAllWithProjectionsGiven_ShouldRetrieveSpecifiedValues(
      ScanType scanType) {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @ParameterizedTest // 参数化测试注解
  @EnumSource(ScanType.class) // 使用ScanType枚举作为参数源
  public void scanOrGetScanner_ScanAllGivenForNonExisting_ShouldReturnEmpty(ScanType scanType) {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void getScanner_ScanGivenForCommittedRecord_ShouldReturnRecords() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void putAndCommit_PutGivenForNonExisting_ShouldCreateRecord() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void putAndCommit_PutGivenForExisting_ShouldUpdateRecord() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void putWithNullValueAndCommit_ShouldCreateRecordProperly() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void putAndCommit_GetsAndPutsGiven_ShouldCommitProperly() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void putAndAbort_ShouldNotCreateRecord() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void putAndRollback_ShouldNotCreateRecord() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void deleteAndCommit_DeleteGivenForExistingAfterRead_ShouldDeleteRecord() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void deleteAndCommit_DeleteGivenForExisting_ShouldDeleteRecord() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void deleteAndAbort_ShouldNotDeleteRecord() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void deleteAndRollback_ShouldNotDeleteRecord() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void mutateAndCommit_AfterRead_ShouldMutateRecordsProperly() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void mutateAndCommit_ShouldMutateRecordsProperly() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void batch_ShouldBatchProperly() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void
      get_GetWithProjectionOnNonPrimaryKeyColumnsForGivenForCommittedRecord_ShouldReturnOnlyProjectedColumns() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @ParameterizedTest // 参数化测试注解
  @EnumSource(ScanType.class) // 使用ScanType枚举作为参数源
  public void
      scanOrGetScanner_ScanWithProjectionsGivenOnNonPrimaryKeyColumnsForCommittedRecord_ShouldReturnOnlyProjectedColumns(
          ScanType scanType) {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @ParameterizedTest // 参数化测试注解
  @EnumSource(ScanType.class) // 使用ScanType枚举作为参数源
  public void
      scanOrGetScanner_ScanAllWithProjectionsGivenOnNonPrimaryKeyColumnsForCommittedRecord_ShouldReturnOnlyProjectedColumns(
          ScanType scanType) {} // 空实现

  @Disabled("Single CRUD operation transactions don't support resuming a transaction") // 禁用此测试，因为单CRUD操作事务不支持恢复事务
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void resume_WithBeginningTransaction_ShouldReturnBegunTransaction() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support resuming a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void resume_WithoutBeginningTransaction_ShouldThrowTransactionNotFoundException() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support resuming a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void
      resume_WithBeginningAndCommittingTransaction_ShouldThrowTransactionNotFoundException() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support resuming a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void
      resume_WithBeginningAndRollingBackTransaction_ShouldThrowTransactionNotFoundException() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support resuming a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void get_DefaultNamespaceGiven_ShouldWorkProperly() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void scan_DefaultNamespaceGiven_ShouldWorkProperly() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void getScanner_DefaultNamespaceGiven_ShouldWorkProperly() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void put_DefaultNamespaceGiven_ShouldWorkProperly() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void insert_DefaultNamespaceGiven_ShouldWorkProperly() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void upsert_DefaultNamespaceGiven_ShouldWorkProperly() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void update_DefaultNamespaceGiven_ShouldWorkProperly() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void delete_DefaultNamespaceGiven_ShouldWorkProperly() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void mutate_DefaultNamespaceGiven_ShouldWorkProperly() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void batch_DefaultNamespaceGiven_ShouldWorkProperly() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void put_withPutIfWithVerifiedCondition_shouldPutProperly() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void put_withPutIfExistsWhenRecordExists_shouldPutProperly() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void put_withPutIfNotExistsWhenRecordDoesNotExist_shouldPutProperly() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void delete_withDeleteIfWithVerifiedCondition_shouldDeleteProperly() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void delete_withDeleteIfExistsWhenRecordsExists_shouldDeleteProperly() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void put_withPutIfWhenRecordDoesNotExist_shouldThrowUnsatisfiedConditionException() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void
      put_withPutIfExistsWhenRecordDoesNotExist_shouldThrowUnsatisfiedConditionException() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void put_withPutIfNotExistsWhenRecordExists_shouldThrowUnsatisfiedConditionException() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void
      delete_withDeleteIfExistsWhenRecordDoesNotExist_shouldThrowUnsatisfiedConditionException() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void
      delete_withDeleteIfWithNonVerifiedCondition_shouldThrowUnsatisfiedConditionException() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void put_withPutIfWithNonVerifiedCondition_shouldThrowUnsatisfiedConditionException() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void insertAndCommit_InsertGivenForNonExisting_ShouldCreateRecord() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void
      insertAndCommit_InsertGivenForExisting_ShouldThrowCrudConflictExceptionOrCommitConflictException() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void upsertAndCommit_UpsertGivenForNonExisting_ShouldCreateRecord() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void upsertAndCommit_UpsertGivenForExisting_ShouldUpdateRecord() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void updateAndCommit_UpdateGivenForNonExisting_ShouldDoNothing() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void
      updateAndCommit_UpdateWithUpdateIfExistsGivenForNonExisting_ShouldThrowUnsatisfiedConditionException() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void updateAndCommit_UpdateGivenForExisting_ShouldUpdateRecord() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void updateAndCommit_UpdateWithUpdateIfExistsGivenForExisting_ShouldUpdateRecord() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void update_withUpdateIfWithVerifiedCondition_shouldUpdateProperly() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void
      update_withUpdateIfWhenRecordDoesNotExist_shouldThrowUnsatisfiedConditionException() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void
      update_withUpdateIfWithNonVerifiedCondition_shouldThrowUnsatisfiedConditionException() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support getState()") // 禁用此测试，因为单CRUD操作事务不支持获取状态
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void getState_forSuccessfulTransaction_ShouldReturnCommittedState() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support getState()") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void getState_forFailedTransaction_ShouldReturnAbortedState() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support abort()") // 禁用此测试，因为单CRUD操作事务不支持中止
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void abort_forOngoingTransaction_ShouldAbortCorrectly() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support rollback()") // 禁用此测试，因为单CRUD操作事务不支持回滚
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void rollback_forOngoingTransaction_ShouldRollbackCorrectly() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void getAndUpdate_ShouldGetAndUpdateCorrectly() {} // 空实现

  @Disabled(
      "Single CRUD operation transactions don't support executing multiple mutations in a transaction") // 禁用此测试，因为单CRUD操作事务不支持在事务中执行多个变异操作
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void manager_mutate_ShouldMutateRecords() {} // 空实现

  @Disabled(
      "Single CRUD operation transactions don't support executing multiple mutations in a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void manager_batch_ShouldBatchProperly() {} // 空实现

  @Disabled(
      "Single CRUD operation transactions don't support executing multiple mutations in a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void manager_mutate_DefaultNamespaceGiven_ShouldWorkProperly() {} // 空实现

  @Disabled(
      "Single CRUD operation transactions don't support executing multiple mutations in a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @Test // 测试注解
  public void manager_batch_DefaultNamespaceGiven_ShouldWorkProperly() {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @ParameterizedTest // 参数化测试注解
  @EnumSource(ScanType.class) // 使用ScanType枚举作为参数源
  public void scanOrGetScanner_ScanWithConjunctionsGivenForCommittedRecord_ShouldReturnRecords(
      ScanType scanType) {} // 空实现

  @Disabled("Single CRUD operation transactions don't support beginning a transaction") // 禁用此测试
  @Override // 重写父类测试方法
  @ParameterizedTest // 参数化测试注解
  @EnumSource(ScanType.class) // 使用ScanType枚举作为参数源
  public void scanOrGetScanner_ScanGivenForIndexColumnWithConjunctions_ShouldReturnRecords(
      ScanType scanType) {} // 空实现
}
