/*
 * Copyright (c) 2017-present, Scalar DB Inc. All rights reserved.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.scalar.db.transaction.consensuscommit; // 包声明，指定测试类所在的包路径

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于编写断言语句
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ的异常断言方法，用于验证异常抛出
import static org.mockito.ArgumentMatchers.any; // 导入Mockito的any匹配器，用于匹配任意参数
import static org.mockito.ArgumentMatchers.anyString; // 导入Mockito的anyString匹配器，用于匹配任意字符串参数
import static org.mockito.ArgumentMatchers.eq; // 导入Mockito的eq匹配器，用于精确匹配参数值
import static org.mockito.Mockito.doReturn; // 导入Mockito的doReturn方法，用于设置mock对象的返回值
import static org.mockito.Mockito.doThrow; // 导入Mockito的doThrow方法，用于设置mock对象抛出异常
import static org.mockito.Mockito.mock; // 导入Mockito的mock方法，用于创建mock对象
import static org.mockito.Mockito.spy; // 导入Mockito的spy方法，用于创建部分mock对象
import static org.mockito.Mockito.verify; // 导入Mockito的verify方法，用于验证方法调用
import static org.mockito.Mockito.when; // 导入Mockito的when方法，用于设置mock对象的行为

import com.scalar.db.api.CrudOperable; // 导入CrudOperable接口，定义CRUD操作的基本能力
import com.scalar.db.api.Delete; // 导入Delete类，表示删除操作
import com.scalar.db.api.DistributedStorage; // 导入DistributedStorage接口，定义分布式存储的基本操作
import com.scalar.db.api.DistributedStorageAdmin; // 导入DistributedStorageAdmin接口，定义分布式存储的管理操作
import com.scalar.db.api.Get; // 导入Get类，表示获取操作
import com.scalar.db.api.Insert; // 导入Insert类，表示插入操作
import com.scalar.db.api.Mutation; // 导入Mutation接口，表示数据变更操作的基类
import com.scalar.db.api.Operation; // 导入Operation接口，表示数据库操作的基类
import com.scalar.db.api.Put; // 导入Put类，表示插入或更新操作
import com.scalar.db.api.Result; // 导入Result接口，表示查询结果
import com.scalar.db.api.Scan; // 导入Scan类，表示扫描操作
import com.scalar.db.api.TransactionCrudOperable; // 导入TransactionCrudOperable接口，定义事务内的CRUD操作
import com.scalar.db.api.TransactionManagerCrudOperable; // 导入TransactionManagerCrudOperable接口，定义事务管理器的CRUD操作
import com.scalar.db.api.TransactionState; // 导入TransactionState枚举，定义事务的状态
import com.scalar.db.api.TwoPhaseCommitTransaction; // 导入TwoPhaseCommitTransaction接口，定义两阶段提交事务
import com.scalar.db.api.TwoPhaseCommitTransactionManager; // 导入TwoPhaseCommitTransactionManager接口，定义两阶段提交事务管理器
import com.scalar.db.api.Update; // 导入Update类，表示更新操作
import com.scalar.db.api.Upsert; // 导入Upsert类，表示插入或更新操作
import com.scalar.db.common.ActiveTransactionManagedTwoPhaseCommitTransactionManager; // 导入活动事务管理的两阶段提交事务管理器
import com.scalar.db.common.DecoratedTwoPhaseCommitTransaction; // 导入装饰器模式的两阶段提交事务
import com.scalar.db.config.DatabaseConfig; // 导入DatabaseConfig类，定义数据库配置
import com.scalar.db.exception.transaction.CommitConflictException; // 导入提交冲突异常
import com.scalar.db.exception.transaction.CommitException; // 导入提交异常
import com.scalar.db.exception.transaction.CrudConflictException; // 导入CRUD冲突异常
import com.scalar.db.exception.transaction.CrudException; // 导入CRUD异常
import com.scalar.db.exception.transaction.PreparationConflictException; // 导入准备阶段冲突异常
import com.scalar.db.exception.transaction.RollbackException; // 导入回滚异常
import com.scalar.db.exception.transaction.TransactionException; // 导入事务异常基类
import com.scalar.db.exception.transaction.TransactionNotFoundException; // 导入事务未找到异常
import com.scalar.db.exception.transaction.UnknownTransactionStatusException; // 导入未知事务状态异常
import com.scalar.db.exception.transaction.ValidationConflictException; // 导入验证冲突异常
import com.scalar.db.io.Key; // 导入Key类，表示数据库记录的主键
import com.scalar.db.transaction.consensuscommit.Coordinator.State; // 导入协调器的状态类
import java.util.Arrays; // 导入Arrays工具类，用于数组操作
import java.util.Collections; // 导入Collections工具类，用于集合操作
import java.util.Iterator; // 导入Iterator接口，用于迭代器
import java.util.List; // 导入List接口，表示列表集合
import java.util.Optional; // 导入Optional类，用于可能为空的值
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记在每个测试方法前执行的方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于自动创建mock对象
import org.mockito.MockitoAnnotations; // 导入Mockito的MockitoAnnotations类，用于初始化mock对象

public class TwoPhaseConsensusCommitManagerTest { // 测试类：两阶段共识提交事务管理器的单元测试，验证事务管理器的各种操作行为
  private static final String ANY_TX_ID = "any_id"; // 定义常量：任意事务ID，用于测试中作为通用的事务标识符

  @Mock private DistributedStorage storage; // Mock对象：分布式存储接口，用于模拟底层数据存储操作
  @Mock private DistributedStorageAdmin admin; // Mock对象：分布式存储管理接口，用于模拟存储管理操作
  @Mock private ConsensusCommitConfig config; // Mock对象：共识提交配置，用于模拟配置参数
  @Mock private DatabaseConfig databaseConfig; // Mock对象：数据库配置，用于模拟数据库相关配置
  @Mock private Coordinator coordinator; // Mock对象：协调器，用于模拟事务协调功能
  @Mock private ParallelExecutor parallelExecutor; // Mock对象：并行执行器，用于模拟并行操作
  @Mock private RecoveryExecutor recoveryExecutor; // Mock对象：恢复执行器，用于模拟事务恢复操作
  @Mock private CrudHandler crud; // Mock对象：CRUD处理器，用于模拟CRUD操作处理
  @Mock private CommitHandler commit; // Mock对象：提交处理器，用于模拟提交操作处理

  private TwoPhaseConsensusCommitManager manager; // 测试目标对象：两阶段共识提交事务管理器实例

  @BeforeEach // JUnit5注解：在每个测试方法执行前运行此方法
  public void setUp() throws Exception { // 测试初始化方法：设置测试环境和初始化mock对象
    MockitoAnnotations.openMocks(this).close(); // 初始化所有@Mock注解标记的字段为mock对象

    // Arrange // 测试准备阶段标记
    when(config.getIsolation()).thenReturn(Isolation.SNAPSHOT); // 设置mock配置返回快照隔离级别

    manager = // 创建测试目标对象实例
        new TwoPhaseConsensusCommitManager( // 构造两阶段共识提交事务管理器
            storage, // 注入分布式存储mock对象
            admin, // 注入存储管理mock对象
            config, // 注入配置mock对象
            databaseConfig, // 注入数据库配置mock对象
            coordinator, // 注入协调器mock对象
            parallelExecutor, // 注入并行执行器mock对象
            recoveryExecutor, // 注入恢复执行器mock对象
            crud, // 注入CRUD处理器mock对象
            commit); // 注入提交处理器mock对象
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void begin_NoArgumentGiven_ReturnWithSomeTxIdAndSnapshotIsolation() { // 测试方法：验证无参数调用begin方法时返回带有事务ID和快照隔离级别的事务
    // Arrange // 测试准备阶段标记

    // Act // 测试执行阶段标记
    TwoPhaseConsensusCommit transaction = (TwoPhaseConsensusCommit) manager.begin(); // 调用begin方法开始新事务并转换为两阶段共识提交事务类型

    // Assert // 测试断言阶段标记
    assertThat(transaction.getTransactionContext().transactionId).isNotNull(); // 验证事务ID不为空
    assertThat(transaction.getTransactionContext().isolation).isEqualTo(Isolation.SNAPSHOT); // 验证事务隔离级别为快照隔离
    assertThat(transaction.getTransactionContext().readOnly).isFalse(); // 验证事务不是只读事务
    assertThat(transaction.getCrudHandler()).isEqualTo(crud); // 验证事务使用的CRUD处理器是mock的crud对象
    assertThat(transaction.getCommitHandler()).isEqualTo(commit); // 验证事务使用的提交处理器是mock的commit对象
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void begin_TxIdGiven_ReturnWithSpecifiedTxIdAndSnapshotIsolation() { // 测试方法：验证指定事务ID调用begin方法时返回指定ID和快照隔离级别的事务
    // Arrange // 测试准备阶段标记

    // Act // 测试执行阶段标记
    TwoPhaseConsensusCommit transaction = (TwoPhaseConsensusCommit) manager.begin(ANY_TX_ID); // 调用begin方法并传入指定事务ID

    // Assert // 测试断言阶段标记
    assertThat(transaction.getTransactionContext().transactionId).isEqualTo(ANY_TX_ID); // 验证返回的事务ID与指定的ID一致
    assertThat(transaction.getTransactionContext().isolation).isEqualTo(Isolation.SNAPSHOT); // 验证事务隔离级别为快照隔离
    assertThat(transaction.getTransactionContext().readOnly).isFalse(); // 验证事务不是只读事务
    assertThat(transaction.getCrudHandler()).isEqualTo(crud); // 验证事务使用的CRUD处理器是mock的crud对象
    assertThat(transaction.getCommitHandler()).isEqualTo(commit); // 验证事务使用的提交处理器是mock的commit对象
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void begin_CalledTwice_ShouldReturnTransactionsWithSharedHandlers() { // 测试方法：验证两次调用begin方法返回的事务共享相同的处理器
    // Arrange // 测试准备阶段标记

    // Act // 测试执行阶段标记
    TwoPhaseConsensusCommit transaction1 = (TwoPhaseConsensusCommit) manager.begin(); // 第一次调用begin方法获取事务1
    TwoPhaseConsensusCommit transaction2 = (TwoPhaseConsensusCommit) manager.begin(); // 第二次调用begin方法获取事务2

    // Assert // 测试断言阶段标记
    assertThat(transaction1.getCrudHandler()).isSameAs(transaction2.getCrudHandler()); // 验证两个事务使用同一个CRUD处理器实例
    assertThat(transaction1.getCommitHandler()).isSameAs(transaction2.getCommitHandler()); // 验证两个事务使用同一个提交处理器实例
    assertThat(transaction1.getTransactionContext()) // 验证两个事务的事务上下文
        .isNotSameAs(transaction2.getTransactionContext()); // 不是同一个实例（每个事务有独立的上下文）
    assertThat(transaction1.getId()).isNotEqualTo(transaction2.getId()); // 验证两个事务的ID不同
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void begin_CalledTwiceWithSameTxId_ThrowTransactionException() // 测试方法：验证用相同事务ID两次调用begin方法时抛出事务异常
      throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransactionManager manager = // 创建活动事务管理的事务管理器实例
        new ActiveTransactionManagedTwoPhaseCommitTransactionManager(this.manager, -1); // 使用原始管理器构造，-1表示不限制活动事务数量

    // Act Assert // 测试执行和断言阶段标记
    manager.begin(ANY_TX_ID); // 第一次调用begin方法
    assertThatThrownBy(() -> manager.begin(ANY_TX_ID)).isInstanceOf(TransactionException.class); // 验证第二次调用相同ID时抛出事务异常
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void begin_NoArgumentGiven_WithGroupCommitEnabled_ShouldThrowException() { // 测试方法：验证启用组提交时无参数调用begin方法抛出异常
    // Arrange // 测试准备阶段标记
    when(config.isCoordinatorGroupCommitEnabled()).thenReturn(true); // 设置mock配置返回启用协调器组提交

    // Act Assert // 测试执行和断言阶段标记
    assertThatThrownBy(() -> manager.begin()).isInstanceOf(IllegalArgumentException.class); // 验证调用begin方法时抛出非法参数异常
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void begin_TxIdGiven_WithGroupCommitEnabled_ShouldThrowException() { // 测试方法：验证启用组提交时指定事务ID调用begin方法抛出异常
    // Arrange // 测试准备阶段标记
    when(config.isCoordinatorGroupCommitEnabled()).thenReturn(true); // 设置mock配置返回启用协调器组提交

    // Act Assert // 测试执行和断言阶段标记
    assertThatThrownBy(() -> manager.begin(ANY_TX_ID)).isInstanceOf(IllegalArgumentException.class); // 验证调用begin方法时抛出非法参数异常
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void start_NoArgumentGiven_ReturnWithSomeTxIdAndSnapshotIsolation() // 测试方法：验证无参数调用start方法时返回带有事务ID和快照隔离级别的事务
      throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记

    // Act // 测试执行阶段标记
    TwoPhaseConsensusCommit transaction = (TwoPhaseConsensusCommit) manager.start(); // 调用start方法开始新事务

    // Assert // 测试断言阶段标记
    assertThat(transaction.getTransactionContext().transactionId).isNotNull(); // 验证事务ID不为空
    assertThat(transaction.getTransactionContext().isolation).isEqualTo(Isolation.SNAPSHOT); // 验证事务隔离级别为快照隔离
    assertThat(transaction.getTransactionContext().readOnly).isFalse(); // 验证事务不是只读事务
    assertThat(transaction.getCrudHandler()).isEqualTo(crud); // 验证事务使用的CRUD处理器是mock的crud对象
    assertThat(transaction.getCommitHandler()).isEqualTo(commit); // 验证事务使用的提交处理器是mock的commit对象
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void start_TxIdGiven_ReturnWithSpecifiedTxIdAndSnapshotIsolation() // 测试方法：验证指定事务ID调用start方法时返回指定ID和快照隔离级别的事务
      throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记

    // Act // 测试执行阶段标记
    TwoPhaseConsensusCommit transaction = (TwoPhaseConsensusCommit) manager.start(ANY_TX_ID); // 调用start方法并传入指定事务ID

    // Assert // 测试断言阶段标记
    assertThat(transaction.getTransactionContext().transactionId).isEqualTo(ANY_TX_ID); // 验证返回的事务ID与指定的ID一致
    assertThat(transaction.getTransactionContext().isolation).isEqualTo(Isolation.SNAPSHOT); // 验证事务隔离级别为快照隔离
    assertThat(transaction.getTransactionContext().readOnly).isFalse(); // 验证事务不是只读事务
    assertThat(transaction.getCrudHandler()).isEqualTo(crud); // 验证事务使用的CRUD处理器是mock的crud对象
    assertThat(transaction.getCommitHandler()).isEqualTo(commit); // 验证事务使用的提交处理器是mock的commit对象
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void start_CalledTwice_ShouldReturnTransactionsWithSharedHandlers() // 测试方法：验证两次调用start方法返回的事务共享相同的处理器
      throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记

    // Act // 测试执行阶段标记
    TwoPhaseConsensusCommit transaction1 = (TwoPhaseConsensusCommit) manager.start(); // 第一次调用start方法获取事务1
    TwoPhaseConsensusCommit transaction2 = (TwoPhaseConsensusCommit) manager.start(); // 第二次调用start方法获取事务2

    // Assert // 测试断言阶段标记
    assertThat(transaction1.getCrudHandler()).isSameAs(transaction2.getCrudHandler()); // 验证两个事务使用同一个CRUD处理器实例
    assertThat(transaction1.getCommitHandler()).isSameAs(transaction2.getCommitHandler()); // 验证两个事务使用同一个提交处理器实例
    assertThat(transaction1.getTransactionContext()) // 验证两个事务的事务上下文
        .isNotSameAs(transaction2.getTransactionContext()); // 不是同一个实例（每个事务有独立的上下文）
    assertThat(transaction1.getId()).isNotEqualTo(transaction2.getId()); // 验证两个事务的ID不同
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void start_CalledTwiceWithSameTxId_ThrowTransactionException() // 测试方法：验证用相同事务ID两次调用start方法时抛出事务异常
      throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransactionManager manager = // 创建活动事务管理的事务管理器实例
        new ActiveTransactionManagedTwoPhaseCommitTransactionManager(this.manager, -1); // 使用原始管理器构造，-1表示不限制活动事务数量

    // Act Assert // 测试执行和断言阶段标记
    manager.start(ANY_TX_ID); // 第一次调用start方法
    assertThatThrownBy(() -> manager.start(ANY_TX_ID)).isInstanceOf(TransactionException.class); // 验证第二次调用相同ID时抛出事务异常
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void start_NoArgumentGiven_WithGroupCommitEnabled_ShouldThrowException() { // 测试方法：验证启用组提交时无参数调用start方法抛出异常
    // Arrange // 测试准备阶段标记
    when(config.isCoordinatorGroupCommitEnabled()).thenReturn(true); // 设置mock配置返回启用协调器组提交

    // Act Assert // 测试执行和断言阶段标记
    assertThatThrownBy(() -> manager.start()).isInstanceOf(IllegalArgumentException.class); // 验证调用start方法时抛出非法参数异常
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void start_TxIdGiven_WithGroupCommitEnabled_ShouldThrowException() { // 测试方法：验证启用组提交时指定事务ID调用start方法抛出异常
    // Arrange // 测试准备阶段标记
    when(config.isCoordinatorGroupCommitEnabled()).thenReturn(true); // 设置mock配置返回启用协调器组提交

    // Act Assert // 测试执行和断言阶段标记
    assertThatThrownBy(() -> manager.start(ANY_TX_ID)).isInstanceOf(IllegalArgumentException.class); // 验证调用start方法时抛出非法参数异常
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void join_TxIdGiven_ReturnWithSpecifiedTxIdAndSnapshotIsolation() // 测试方法：验证指定事务ID调用join方法时返回指定ID和快照隔离级别的事务
      throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransactionManager manager = // 创建活动事务管理的事务管理器实例
        new ActiveTransactionManagedTwoPhaseCommitTransactionManager(this.manager, -1); // 使用原始管理器构造

    // Act // 测试执行阶段标记
    TwoPhaseConsensusCommit transaction = // 调用join方法并获取原始事务对象
        (TwoPhaseConsensusCommit) // 强制类型转换为两阶段共识提交事务
            ((DecoratedTwoPhaseCommitTransaction) manager.join(ANY_TX_ID)).getOriginalTransaction(); // 先获取装饰器事务再获取原始事务

    // Assert // 测试断言阶段标记
    assertThat(transaction.getTransactionContext().transactionId).isEqualTo(ANY_TX_ID); // 验证返回的事务ID与指定的ID一致
    assertThat(transaction.getTransactionContext().isolation).isEqualTo(Isolation.SNAPSHOT); // 验证事务隔离级别为快照隔离
    assertThat(transaction.getTransactionContext().readOnly).isFalse(); // 验证事务不是只读事务
    assertThat(transaction.getCrudHandler()).isEqualTo(crud); // 验证事务使用的CRUD处理器是mock的crud对象
    assertThat(transaction.getCommitHandler()).isEqualTo(commit); // 验证事务使用的提交处理器是mock的commit对象
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void join_CalledAfterJoinWithSameTxId_ReturnSameTransactionObject() // 测试方法：验证用相同事务ID两次调用join方法时返回同一个事务对象
      throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransactionManager manager = // 创建活动事务管理的事务管理器实例
        new ActiveTransactionManagedTwoPhaseCommitTransactionManager(this.manager, -1); // 使用原始管理器构造

    TwoPhaseCommitTransaction transaction1 = manager.join(ANY_TX_ID); // 第一次调用join方法获取事务1

    // Act // 测试执行阶段标记
    TwoPhaseCommitTransaction transaction2 = manager.join(ANY_TX_ID); // 第二次调用join方法获取事务2

    // Assert // 测试断言阶段标记
    assertThat(transaction1).isEqualTo(transaction2); // 验证两个事务对象相等（是同一个实例）
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void join_TxIdGiven_WithGroupCommitEnabled_ShouldThrowException() { // 测试方法：验证启用组提交时指定事务ID调用join方法抛出异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransactionManager manager = // 创建活动事务管理的事务管理器实例
        new ActiveTransactionManagedTwoPhaseCommitTransactionManager(this.manager, -1); // 使用原始管理器构造

    when(config.isCoordinatorGroupCommitEnabled()).thenReturn(true); // 设置mock配置返回启用协调器组提交

    // Act Assert // 测试执行和断言阶段标记
    assertThatThrownBy(() -> manager.join(ANY_TX_ID)).isInstanceOf(IllegalArgumentException.class); // 验证调用join方法时抛出非法参数异常
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void resume_CalledWithBegin_ReturnSameTransactionObject() // 测试方法：验证调用begin后用resume方法返回同一个事务对象
      throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransactionManager manager = // 创建活动事务管理的事务管理器实例
        new ActiveTransactionManagedTwoPhaseCommitTransactionManager(this.manager, -1); // 使用原始管理器构造

    TwoPhaseCommitTransaction transaction1 = manager.begin(ANY_TX_ID); // 调用begin方法获取事务1

    // Act // 测试执行阶段标记
    TwoPhaseCommitTransaction transaction2 = manager.resume(ANY_TX_ID); // 调用resume方法获取事务2

    // Assert // 测试断言阶段标记
    assertThat(transaction1).isEqualTo(transaction2); // 验证两个事务对象相等（是同一个实例）
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void resume_CalledWithJoin_ReturnSameTransactionObject() // 测试方法：验证调用join后用resume方法返回同一个事务对象
      throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransactionManager manager = // 创建活动事务管理的事务管理器实例
        new ActiveTransactionManagedTwoPhaseCommitTransactionManager(this.manager, -1); // 使用原始管理器构造

    TwoPhaseCommitTransaction transaction1 = manager.join(ANY_TX_ID); // 调用join方法获取事务1

    // Act // 测试执行阶段标记
    TwoPhaseCommitTransaction transaction2 = manager.resume(ANY_TX_ID); // 调用resume方法获取事务2

    // Assert // 测试断言阶段标记
    assertThat(transaction1).isEqualTo(transaction2); // 验证两个事务对象相等（是同一个实例）
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void resume_CalledWithoutBeginOrJoin_ThrowTransactionNotFoundException() { // 测试方法：验证未调用begin或join时调用resume方法抛出事务未找到异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransactionManager manager = // 创建活动事务管理的事务管理器实例
        new ActiveTransactionManagedTwoPhaseCommitTransactionManager(this.manager, -1); // 使用原始管理器构造

    // Act Assert // 测试执行和断言阶段标记
    assertThatThrownBy(() -> manager.resume(ANY_TX_ID)) // 验证调用resume方法时
        .isInstanceOf(TransactionNotFoundException.class); // 抛出事务未找到异常
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void resume_CalledWithBeginAndCommit_ThrowTransactionNotFoundException() // 测试方法：验证调用begin和commit后调用resume方法抛出事务未找到异常
      throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransactionManager manager = // 创建活动事务管理的事务管理器实例
        new ActiveTransactionManagedTwoPhaseCommitTransactionManager(this.manager, -1); // 使用原始管理器构造

    TwoPhaseCommitTransaction transaction = manager.begin(ANY_TX_ID); // 调用begin方法获取事务
    transaction.prepare(); // 调用prepare方法准备事务
    transaction.commit(); // 调用commit方法提交事务

    // Act Assert // 测试执行和断言阶段标记
    assertThatThrownBy(() -> manager.resume(ANY_TX_ID)) // 验证调用resume方法时
        .isInstanceOf(TransactionNotFoundException.class); // 抛出事务未找到异常
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void resume_CalledWithBeginAndCommit_CommitExceptionThrown_ReturnSameTransactionObject() // 测试方法：验证调用begin和commit时抛出提交异常后调用resume方法返回同一个事务对象
      throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransactionManager manager = // 创建活动事务管理的事务管理器实例
        new ActiveTransactionManagedTwoPhaseCommitTransactionManager(this.manager, -1); // 使用原始管理器构造

    doThrow(CommitConflictException.class).when(commit).commitState(any()); // 设置mock的commit对象在调用commitState方法时抛出提交冲突异常

    TwoPhaseCommitTransaction transaction1 = manager.begin(ANY_TX_ID); // 调用begin方法获取事务1
    transaction1.prepare(); // 调用prepare方法准备事务
    try { // 尝试执行可能抛出异常的代码
      transaction1.commit(); // 调用commit方法提交事务
    } catch (CommitException ignored) { // 捕获提交异常
      // expected // 预期的异常，忽略
    }

    // Act // 测试执行阶段标记
    TwoPhaseCommitTransaction transaction2 = manager.resume(ANY_TX_ID); // 调用resume方法获取事务2

    // Assert // 测试断言阶段标记
    assertThat(transaction1).isEqualTo(transaction2); // 验证两个事务对象相等（是同一个实例）
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void resume_CalledWithBeginAndRollback_ThrowTransactionNotFoundException() // 测试方法：验证调用begin和rollback后调用resume方法抛出事务未找到异常
      throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransactionManager manager = // 创建活动事务管理的事务管理器实例
        new ActiveTransactionManagedTwoPhaseCommitTransactionManager(this.manager, -1); // 使用原始管理器构造

    TwoPhaseCommitTransaction transaction = manager.begin(ANY_TX_ID); // 调用begin方法获取事务
    transaction.prepare(); // 调用prepare方法准备事务
    transaction.rollback(); // 调用rollback方法回滚事务

    // Act Assert // 测试执行和断言阶段标记
    assertThatThrownBy(() -> manager.resume(ANY_TX_ID)) // 验证调用resume方法时
        .isInstanceOf(TransactionNotFoundException.class); // 抛出事务未找到异常
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void
      resume_CalledWithBeginAndRollback_RollbackExceptionThrown_ThrowTransactionNotFoundException() // 测试方法：验证调用begin和rollback时抛出回滚异常后调用resume方法抛出事务未找到异常
          throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransactionManager manager = // 创建活动事务管理的事务管理器实例
        new ActiveTransactionManagedTwoPhaseCommitTransactionManager(this.manager, -1); // 使用原始管理器构造

    doThrow(UnknownTransactionStatusException.class).when(commit).abortState(any()); // 设置mock的commit对象在调用abortState方法时抛出未知事务状态异常

    TwoPhaseCommitTransaction transaction1 = manager.begin(ANY_TX_ID); // 调用begin方法获取事务1
    try { // 尝试执行可能抛出异常的代码
      transaction1.rollback(); // 调用rollback方法回滚事务
    } catch (RollbackException ignored) { // 捕获回滚异常
      // expected // 预期的异常，忽略
    }

    // Act Assert // 测试执行和断言阶段标记
    assertThatThrownBy(() -> manager.resume(ANY_TX_ID)) // 验证调用resume方法时
        .isInstanceOf(TransactionNotFoundException.class); // 抛出事务未找到异常
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void check_StateReturned_ReturnTheState() throws CoordinatorException { // 测试方法：验证协调器返回状态时check方法返回该状态
    // Arrange // 测试准备阶段标记
    TransactionState expected = TransactionState.COMMITTED; // 设置期望的事务状态为已提交
    when(coordinator.getState(ANY_TX_ID)).thenReturn(Optional.of(new State(ANY_TX_ID, expected))); // 设置mock的协调器返回包含已提交状态的Optional

    // Act // 测试执行阶段标记
    TransactionState actual = manager.getState(ANY_TX_ID); // 调用getState方法获取实际的事务状态

    // Assert // 测试断言阶段标记
    assertThat(actual).isEqualTo(expected); // 验证实际状态与期望状态一致
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void check_StateIsEmpty_ReturnUnknown() throws CoordinatorException { // 测试方法：验证协调器返回空状态时check方法返回未知状态
    // Arrange // 测试准备阶段标记
    when(coordinator.getState(ANY_TX_ID)).thenReturn(Optional.empty()); // 设置mock的协调器返回空的Optional

    // Act // 测试执行阶段标记
    TransactionState actual = manager.getState(ANY_TX_ID); // 调用getState方法获取实际的事务状态

    // Assert // 测试断言阶段标记
    assertThat(actual).isEqualTo(TransactionState.UNKNOWN); // 验证实际状态为未知状态
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void check_CoordinatorExceptionThrown_ReturnUnknown() throws CoordinatorException { // 测试方法：验证协调器抛出异常时check方法返回未知状态
    // Arrange // 测试准备阶段标记
    CoordinatorException toThrow = mock(CoordinatorException.class); // 创建协调器异常的mock对象
    when(coordinator.getState(ANY_TX_ID)).thenThrow(toThrow); // 设置mock的协调器在调用getState方法时抛出异常

    // Act // 测试执行阶段标记
    TransactionState actual = manager.getState(ANY_TX_ID); // 调用getState方法获取实际的事务状态

    // Assert // 测试断言阶段标记
    assertThat(actual).isEqualTo(TransactionState.UNKNOWN); // 验证实际状态为未知状态
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void rollback_CommitHandlerReturnsAborted_ShouldReturnTheState() // 测试方法：验证提交处理器返回已中止状态时rollback方法返回该状态
      throws UnknownTransactionStatusException { // 方法可能抛出未知事务状态异常
    // Arrange // 测试准备阶段标记
    TransactionState expected = TransactionState.ABORTED; // 设置期望的事务状态为已中止
    when(commit.abortState(ANY_TX_ID)).thenReturn(expected); // 设置mock的commit对象返回已中止状态

    // Act // 测试执行阶段标记
    TransactionState actual = manager.rollback(ANY_TX_ID); // 调用rollback方法获取实际的事务状态

    // Assert // 测试断言阶段标记
    assertThat(actual).isEqualTo(expected); // 验证实际状态与期望状态一致
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void rollback_CommitHandlerReturnsCommitted_ShouldReturnTheState() // 测试方法：验证提交处理器返回已提交状态时rollback方法返回该状态
      throws UnknownTransactionStatusException { // 方法可能抛出未知事务状态异常
    // Arrange // 测试准备阶段标记
    TransactionState expected = TransactionState.COMMITTED; // 设置期望的事务状态为已提交
    when(commit.abortState(ANY_TX_ID)).thenReturn(expected); // 设置mock的commit对象返回已提交状态

    // Act // 测试执行阶段标记
    TransactionState actual = manager.rollback(ANY_TX_ID); // 调用rollback方法获取实际的事务状态

    // Assert // 测试断言阶段标记
    assertThat(actual).isEqualTo(expected); // 验证实际状态与期望状态一致
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void rollback_CommitHandlerThrowsUnknownTransactionStatusException_ShouldReturnUnknown() // 测试方法：验证提交处理器抛出未知事务状态异常时rollback方法返回未知状态
      throws UnknownTransactionStatusException { // 方法可能抛出未知事务状态异常
    // Arrange // 测试准备阶段标记
    when(commit.abortState(ANY_TX_ID)).thenThrow(UnknownTransactionStatusException.class); // 设置mock的commit对象抛出未知事务状态异常

    // Act // 测试执行阶段标记
    TransactionState actual = manager.rollback(ANY_TX_ID); // 调用rollback方法获取实际的事务状态

    // Assert // 测试断言阶段标记
    assertThat(actual).isEqualTo(TransactionState.UNKNOWN); // 验证实际状态为未知状态
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void abort_CommitHandlerReturnsAborted_ShouldReturnTheState() throws TransactionException { // 测试方法：验证提交处理器返回已中止状态时abort方法返回该状态
    // Arrange // 测试准备阶段标记
    TransactionState expected = TransactionState.ABORTED; // 设置期望的事务状态为已中止
    when(commit.abortState(ANY_TX_ID)).thenReturn(expected); // 设置mock的commit对象返回已中止状态

    // Act // 测试执行阶段标记
    TransactionState actual = manager.abort(ANY_TX_ID); // 调用abort方法获取实际的事务状态

    // Assert // 测试断言阶段标记
    assertThat(actual).isEqualTo(expected); // 验证实际状态与期望状态一致
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void abort_CommitHandlerReturnsCommitted_ShouldReturnTheState() // 测试方法：验证提交处理器返回已提交状态时abort方法返回该状态
      throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记
    TransactionState expected = TransactionState.COMMITTED; // 设置期望的事务状态为已提交
    when(commit.abortState(ANY_TX_ID)).thenReturn(expected); // 设置mock的commit对象返回已提交状态

    // Act // 测试执行阶段标记
    TransactionState actual = manager.abort(ANY_TX_ID); // 调用abort方法获取实际的事务状态

    // Assert // 测试断言阶段标记
    assertThat(actual).isEqualTo(expected); // 验证实际状态与期望状态一致
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void abort_CommitHandlerThrowsUnknownTransactionStatusException_ShouldReturnUnknown() // 测试方法：验证提交处理器抛出未知事务状态异常时abort方法返回未知状态
      throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记
    when(commit.abortState(ANY_TX_ID)).thenThrow(UnknownTransactionStatusException.class); // 设置mock的commit对象抛出未知事务状态异常

    // Act // 测试执行阶段标记
    TransactionState actual = manager.abort(ANY_TX_ID); // 调用abort方法获取实际的事务状态

    // Assert // 测试断言阶段标记
    assertThat(actual).isEqualTo(TransactionState.UNKNOWN); // 验证实际状态为未知状态
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void get_ShouldGet() throws TransactionException { // 测试方法：验证get方法能够正常执行并返回结果
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象

    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy，可以部分mock其行为
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 匹配任意字符串、快照隔离级别、只读为true、自动提交为true的参数

    Get get = // 创建Get操作对象
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("pk", 0)).build(); // 指定命名空间、表名和分区键

    Result result = mock(Result.class); // 创建查询结果的mock对象
    when(transaction.get(get)).thenReturn(Optional.of(result)); // 设置mock的事务对象在调用get方法时返回包含结果的Optional

    // Act // 测试执行阶段标记
    Optional<Result> actual = spied.get(get); // 调用spy的manager对象的get方法执行查询

    // Assert // 测试断言阶段标记
    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证调用了begin方法，参数为任意字符串、快照隔离、只读、自动提交
    verify(transaction).get(get); // 验证调用了事务的get方法
    verify(transaction).prepare(); // 验证调用了事务的prepare方法
    verify(transaction).validate(); // 验证调用了事务的validate方法
    verify(transaction).commit(); // 验证调用了事务的commit方法
    assertThat(actual).isEqualTo(Optional.of(result)); // 验证返回的结果与期望的结果一致
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void get_CrudExceptionThrownByTransactionGet_ShouldThrowCrudException() // 测试方法：验证事务的get方法抛出CRUD异常时get方法抛出CRUD异常
      throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象

    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 匹配任意字符串、快照隔离级别、只读为true、自动提交为true的参数

    Get get = // 创建Get操作对象
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("pk", 0)).build(); // 指定命名空间、表名和分区键
    when(transaction.get(get)).thenThrow(CrudException.class); // 设置mock的事务对象在调用get方法时抛出CRUD异常

    // Act Assert // 测试执行和断言阶段标记
    assertThatThrownBy(() -> spied.get(get)).isInstanceOf(CrudException.class); // 验证调用get方法时抛出CRUD异常

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证调用了begin方法
    verify(transaction).get(get); // 验证调用了事务的get方法
    verify(transaction).rollback(); // 验证调用了事务的rollback方法
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void
      get_PreparationConflictExceptionThrownByTransactionPrepare_ShouldThrowCrudConflictException() // 测试方法：验证事务的prepare方法抛出准备冲突异常时get方法抛出CRUD冲突异常
          throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象

    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 匹配任意字符串、快照隔离级别、只读为true、自动提交为true的参数

    Get get = // 创建Get操作对象
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("pk", 0)).build(); // 指定命名空间、表名和分区键
    doThrow(PreparationConflictException.class).when(transaction).prepare(); // 设置mock的事务对象在调用prepare方法时抛出准备冲突异常

    // Act Assert // 测试执行和断言阶段标记
    assertThatThrownBy(() -> spied.get(get)).isInstanceOf(CrudConflictException.class); // 验证调用get方法时抛出CRUD冲突异常

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证调用了begin方法
    verify(transaction).get(get); // 验证调用了事务的get方法
    verify(transaction).rollback(); // 验证调用了事务的rollback方法
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void
      get_ValidationConflictExceptionThrownByTransactionValidate_ShouldThrowCrudConflictException() // 测试方法：验证事务的validate方法抛出验证冲突异常时get方法抛出CRUD冲突异常
          throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象

    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 匹配任意字符串、快照隔离级别、只读为true、自动提交为true的参数

    Get get = // 创建Get操作对象
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("pk", 0)).build(); // 指定命名空间、表名和分区键
    doThrow(ValidationConflictException.class).when(transaction).validate(); // 设置mock的事务对象在调用validate方法时抛出验证冲突异常

    // Act Assert // 测试执行和断言阶段标记
    assertThatThrownBy(() -> spied.get(get)).isInstanceOf(CrudConflictException.class); // 验证调用get方法时抛出CRUD冲突异常

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证调用了begin方法
    verify(transaction).get(get); // 验证调用了事务的get方法
    verify(transaction).rollback(); // 验证调用了事务的rollback方法
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void
      get_CommitConflictExceptionThrownByTransactionCommit_ShouldThrowCrudConflictException() // 测试方法：验证事务的commit方法抛出提交冲突异常时get方法抛出CRUD冲突异常
          throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象

    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 匹配任意字符串、快照隔离级别、只读为true、自动提交为true的参数

    Get get = // 创建Get操作对象
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("pk", 0)).build(); // 指定命名空间、表名和分区键
    doThrow(CommitConflictException.class).when(transaction).commit(); // 设置mock的事务对象在调用commit方法时抛出提交冲突异常

    // Act Assert // 测试执行和断言阶段标记
    assertThatThrownBy(() -> spied.get(get)).isInstanceOf(CrudConflictException.class); // 验证调用get方法时抛出CRUD冲突异常

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证调用了begin方法
    verify(transaction).get(get); // 验证调用了事务的get方法
    verify(transaction).rollback(); // 验证调用了事务的rollback方法
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void
      get_UnknownTransactionStatusExceptionThrownByTransactionCommit_ShouldThrowUnknownTransactionStatusException() // 测试方法：验证事务的commit方法抛出未知事务状态异常时get方法抛出未知事务状态异常
          throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象

    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 匹配任意字符串、快照隔离级别、只读为true、自动提交为true的参数

    Get get = // 创建Get操作对象
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("pk", 0)).build(); // 指定命名空间、表名和分区键
    doThrow(UnknownTransactionStatusException.class).when(transaction).commit(); // 设置mock的事务对象在调用commit方法时抛出未知事务状态异常

    // Act Assert // 测试执行和断言阶段标记
    assertThatThrownBy(() -> spied.get(get)).isInstanceOf(UnknownTransactionStatusException.class); // 验证调用get方法时抛出未知事务状态异常

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证调用了begin方法
    verify(transaction).get(get); // 验证调用了事务的get方法
    verify(transaction).commit(); // 验证调用了事务的commit方法
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void get_CommitExceptionThrownByTransactionCommit_ShouldThrowUCrudException() // 测试方法：验证事务的commit方法抛出提交异常时get方法抛出CRUD异常
      throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象

    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 匹配任意字符串、快照隔离级别、只读为true、自动提交为true的参数

    Get get = // 创建Get操作对象
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("pk", 0)).build(); // 指定命名空间、表名和分区键
    doThrow(CommitException.class).when(transaction).commit(); // 设置mock的事务对象在调用commit方法时抛出提交异常

    // Act Assert // 测试执行和断言阶段标记
    assertThatThrownBy(() -> spied.get(get)).isInstanceOf(CrudException.class); // 验证调用get方法时抛出CRUD异常

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证调用了begin方法
    verify(transaction).get(get); // 验证调用了事务的get方法
    verify(transaction).commit(); // 验证调用了事务的commit方法
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void scan_ShouldScan() throws TransactionException { // 测试方法：验证scan方法能够正常执行并返回结果
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象

    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 匹配任意字符串、快照隔离级别、只读为true、自动提交为true的参数

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("pk", 0)).build(); // 指定命名空间、表名和分区键

    List<Result> results = // 创建结果列表
        Arrays.asList(mock(Result.class), mock(Result.class), mock(Result.class)); // 创建三个mock的结果对象
    when(transaction.scan(scan)).thenReturn(results); // 设置mock的事务对象在调用scan方法时返回结果列表

    // Act // 测试执行阶段标记
    List<Result> actual = spied.scan(scan); // 调用spy的manager对象的scan方法执行扫描

    // Assert // 测试断言阶段标记
    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证调用了begin方法
    verify(transaction).scan(scan); // 验证调用了事务的scan方法
    verify(transaction).prepare(); // 验证调用了事务的prepare方法
    verify(transaction).validate(); // 验证调用了事务的validate方法
    verify(transaction).commit(); // 验证调用了事务的commit方法
    assertThat(actual).isEqualTo(results); // 验证返回的结果与期望的结果一致
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void getScannerAndScannerOne_ShouldReturnScannerAndReturnProperResult() throws Exception { // 测试方法：验证getScanner和one方法能够正常工作并返回正确结果
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象

    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 匹配任意字符串、快照隔离级别、只读为true、自动提交为true的参数

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofText("p1", "val"))
            .build(); // 指定命名空间、表名和文本类型的分区键

    TransactionCrudOperable.Scanner scanner = mock(TransactionCrudOperable.Scanner.class); // 创建事务CRUD扫描器的mock对象
    when(transaction.getScanner(scan)).thenReturn(scanner); // 设置mock的事务对象在调用getScanner方法时返回扫描器

    Result result1 = mock(Result.class); // 创建第一个结果的mock对象
    Result result2 = mock(Result.class); // 创建第二个结果的mock对象
    Result result3 = mock(Result.class); // 创建第三个结果的mock对象

    when(scanner.one()) // 设置mock的扫描器在调用one方法时依次返回三个结果
        .thenReturn(Optional.of(result1))
        .thenReturn(Optional.of(result2))
        .thenReturn(Optional.of(result3))
        .thenReturn(Optional.empty()); // 最后返回空的Optional表示没有更多结果

    // Act Assert // 测试执行和断言阶段标记
    TransactionManagerCrudOperable.Scanner actual = spied.getScanner(scan); // 调用getScanner方法获取扫描器
    assertThat(actual.one()).hasValue(result1); // 验证第一次调用one方法返回第一个结果
    assertThat(actual.one()).hasValue(result2); // 验证第二次调用one方法返回第二个结果
    assertThat(actual.one()).hasValue(result3); // 验证第三次调用one方法返回第三个结果
    assertThat(actual.one()).isEmpty(); // 验证第四次调用one方法返回空结果
    actual.close(); // 关闭扫描器

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证调用了begin方法
    verify(transaction).prepare(); // 验证调用了事务的prepare方法
    verify(transaction).validate(); // 验证调用了事务的validate方法
    verify(transaction).commit(); // 验证调用了事务的commit方法
    verify(scanner).close(); // 验证调用了扫描器的close方法
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void getScannerAndScannerAll_ShouldReturnScannerAndReturnProperResults() throws Exception { // 测试方法：验证getScanner和all方法能够正常工作并返回正确结果
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象

    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 匹配任意字符串、快照隔离级别、只读为true、自动提交为true的参数

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofText("p1", "val"))
            .build(); // 指定命名空间、表名和文本类型的分区键

    TransactionCrudOperable.Scanner scanner = mock(TransactionCrudOperable.Scanner.class); // 创建事务CRUD扫描器的mock对象
    when(transaction.getScanner(scan)).thenReturn(scanner); // 设置mock的事务对象在调用getScanner方法时返回扫描器

    Result result1 = mock(Result.class); // 创建第一个结果的mock对象
    Result result2 = mock(Result.class); // 创建第二个结果的mock对象
    Result result3 = mock(Result.class); // 创建第三个结果的mock对象

    when(scanner.all()) // 设置mock的扫描器在调用all方法时依次返回结果列表
        .thenReturn(Arrays.asList(result1, result2, result3))
        .thenReturn(Collections.emptyList()); // 第二次返回空列表表示没有更多结果

    // Act Assert // 测试执行和断言阶段标记
    TransactionManagerCrudOperable.Scanner actual = spied.getScanner(scan); // 调用getScanner方法获取扫描器
    List<Result> results = actual.all(); // 调用all方法获取所有结果
    assertThat(results).containsExactly(result1, result2, result3); // 验证返回的结果列表包含三个结果
    assertThat(actual.all()).isEmpty(); // 验证第二次调用all方法返回空列表
    actual.close(); // 关闭扫描器

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证调用了begin方法
    verify(transaction).prepare(); // 验证调用了事务的prepare方法
    verify(transaction).validate(); // 验证调用了事务的validate方法
    verify(transaction).commit(); // 验证调用了事务的commit方法
    verify(scanner).close(); // 验证调用了扫描器的close方法
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void getScannerAndScannerIterator_ShouldReturnScannerAndReturnProperResults() // 测试方法：验证getScanner和iterator方法能够正常工作并返回正确结果
      throws Exception { // 方法可能抛出异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象

    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 匹配任意字符串、快照隔离级别、只读为true、自动提交为true的参数

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofText("p1", "val"))
            .build(); // 指定命名空间、表名和文本类型的分区键

    TransactionCrudOperable.Scanner scanner = mock(TransactionCrudOperable.Scanner.class); // 创建事务CRUD扫描器的mock对象
    when(transaction.getScanner(scan)).thenReturn(scanner); // 设置mock的事务对象在调用getScanner方法时返回扫描器

    Result result1 = mock(Result.class); // 创建第一个结果的mock对象
    Result result2 = mock(Result.class); // 创建第二个结果的mock对象
    Result result3 = mock(Result.class); // 创建第三个结果的mock对象

    when(scanner.one()) // 设置mock的扫描器在调用one方法时依次返回三个结果
        .thenReturn(Optional.of(result1))
        .thenReturn(Optional.of(result2))
        .thenReturn(Optional.of(result3))
        .thenReturn(Optional.empty()); // 最后返回空的Optional表示没有更多结果

    // Act Assert // 测试执行和断言阶段标记
    TransactionManagerCrudOperable.Scanner actual = spied.getScanner(scan); // 调用getScanner方法获取扫描器

    Iterator<Result> iterator = actual.iterator(); // 获取扫描器的迭代器
    assertThat(iterator.hasNext()).isTrue(); // 验证迭代器还有下一个元素
    assertThat(iterator.next()).isEqualTo(result1); // 验证迭代器的下一个元素是第一个结果
    assertThat(iterator.hasNext()).isTrue(); // 验证迭代器还有下一个元素
    assertThat(iterator.next()).isEqualTo(result2); // 验证迭代器的下一个元素是第二个结果
    assertThat(iterator.hasNext()).isTrue(); // 验证迭代器还有下一个元素
    assertThat(iterator.next()).isEqualTo(result3); // 验证迭代器的下一个元素是第三个结果
    assertThat(iterator.hasNext()).isFalse(); // 验证迭代器没有下一个元素
    actual.close(); // 关闭扫描器

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证调用了begin方法
    verify(transaction).prepare(); // 验证调用了事务的prepare方法
    verify(transaction).validate(); // 验证调用了事务的validate方法
    verify(transaction).commit(); // 验证调用了事务的commit方法
    verify(scanner).close(); // 验证调用了扫描器的close方法
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void
      getScanner_CrudExceptionThrownByTransactionGetScanner_ShouldRollbackTransactionAndThrowCrudException() // 测试方法：验证事务的getScanner方法抛出CRUD异常时应该回滚事务并抛出CRUD异常
          throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象

    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 匹配任意字符串、快照隔离级别、只读为true、自动提交为true的参数

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofText("p1", "val"))
            .build(); // 指定命名空间、表名和文本类型的分区键

    when(transaction.getScanner(scan)).thenThrow(CrudException.class); // 设置mock的事务对象在调用getScanner方法时抛出CRUD异常

    // Act Assert // 测试执行和断言阶段标记
    assertThatThrownBy(() -> spied.getScanner(scan)).isInstanceOf(CrudException.class); // 验证调用getScanner方法时抛出CRUD异常

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证调用了begin方法
    verify(transaction).rollback(); // 验证调用了事务的rollback方法
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void
      getScannerAndScannerOne_CrudExceptionThrownByScannerOne_ShouldRollbackTransactionAndThrowCrudException() // 测试方法：验证扫描器的one方法抛出CRUD异常时应该回滚事务并抛出CRUD异常
          throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象

    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 匹配任意字符串、快照隔离级别、只读为true、自动提交为true的参数

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofText("p1", "val"))
            .build(); // 指定命名空间、表名和文本类型的分区键

    TransactionCrudOperable.Scanner scanner = mock(TransactionCrudOperable.Scanner.class); // 创建事务CRUD扫描器的mock对象
    when(transaction.getScanner(scan)).thenReturn(scanner); // 设置mock的事务对象在调用getScanner方法时返回扫描器

    when(scanner.one()).thenThrow(CrudException.class); // 设置mock的扫描器在调用one方法时抛出CRUD异常

    // Act Assert // 测试执行和断言阶段标记
    TransactionManagerCrudOperable.Scanner actual = spied.getScanner(scan); // 调用getScanner方法获取扫描器
    assertThatThrownBy(actual::one).isInstanceOf(CrudException.class); // 验证调用one方法时抛出CRUD异常

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证调用了begin方法
    verify(scanner).close(); // 验证调用了扫描器的close方法
    verify(transaction).rollback(); // 验证调用了事务的rollback方法
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void
      getScannerAndScannerAll_CrudExceptionThrownByScannerAll_ShouldRollbackTransactionAndThrowCrudException() // 测试方法：验证扫描器的all方法抛出CRUD异常时应该回滚事务并抛出CRUD异常
          throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象
    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 匹配任意字符串、快照隔离级别、只读为true、自动提交为true的参数

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofText("p1", "val"))
            .build(); // 指定命名空间、表名和文本类型的分区键

    TransactionCrudOperable.Scanner scanner = mock(TransactionCrudOperable.Scanner.class); // 创建事务CRUD扫描器的mock对象
    when(transaction.getScanner(scan)).thenReturn(scanner); // 设置mock的事务对象在调用getScanner方法时返回扫描器

    when(scanner.all()).thenThrow(CrudException.class); // 设置mock的扫描器在调用all方法时抛出CRUD异常

    // Act Assert // 测试执行和断言阶段标记
    TransactionManagerCrudOperable.Scanner actual = spied.getScanner(scan); // 调用getScanner方法获取扫描器
    assertThatThrownBy(actual::all).isInstanceOf(CrudException.class); // 验证调用all方法时抛出CRUD异常

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证调用了begin方法
    verify(scanner).close(); // 验证调用了扫描器的close方法
    verify(transaction).rollback(); // 验证调用了事务的rollback方法
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void
      getScannerAndScannerClose_CrudExceptionThrownByScannerClose_ShouldRollbackTransactionAndThrowCrudException() // 测试方法：验证扫描器的close方法抛出CRUD异常时应该回滚事务并抛出CRUD异常
          throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象
    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 匹配任意字符串、快照隔离级别、只读为true、自动提交为true的参数

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofText("p1", "val"))
            .build(); // 指定命名空间、表名和文本类型的分区键

    TransactionCrudOperable.Scanner scanner = mock(TransactionCrudOperable.Scanner.class); // 创建事务CRUD扫描器的mock对象
    when(transaction.getScanner(scan)).thenReturn(scanner); // 设置mock的事务对象在调用getScanner方法时返回扫描器

    doThrow(CrudException.class).when(scanner).close(); // 设置mock的扫描器在调用close方法时抛出CRUD异常

    // Act Assert // 测试执行和断言阶段标记
    TransactionManagerCrudOperable.Scanner actual = spied.getScanner(scan); // 调用getScanner方法获取扫描器
    assertThatThrownBy(actual::close).isInstanceOf(CrudException.class); // 验证调用close方法时抛出CRUD异常

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证调用了begin方法
    verify(scanner).close(); // 验证调用了扫描器的close方法
    verify(transaction).rollback(); // 验证调用了事务的rollback方法
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void
      getScannerAndScannerClose_PreparationConflictExceptionThrownByTransactionPrepare_ShouldRollbackTransactionAndThrowCrudConflictException() // 测试方法：验证事务的prepare方法抛出准备冲突异常时应该回滚事务并抛出CRUD冲突异常
          throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象

    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 匹配任意字符串、快照隔离级别、只读为true、自动提交为true的参数
    doThrow(PreparationConflictException.class).when(transaction).prepare(); // 设置mock的事务对象在调用prepare方法时抛出准备冲突异常

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofText("p1", "val"))
            .build(); // 指定命名空间、表名和文本类型的分区键

    TransactionCrudOperable.Scanner scanner = mock(TransactionCrudOperable.Scanner.class); // 创建事务CRUD扫描器的mock对象
    when(transaction.getScanner(scan)).thenReturn(scanner); // 设置mock的事务对象在调用getScanner方法时返回扫描器

    // Act Assert // 测试执行和断言阶段标记
    TransactionManagerCrudOperable.Scanner actual = spied.getScanner(scan); // 调用getScanner方法获取扫描器
    assertThatThrownBy(actual::close).isInstanceOf(CrudConflictException.class); // 验证调用close方法时抛出CRUD冲突异常

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证调用了begin方法
    verify(scanner).close(); // 验证调用了扫描器的close方法
    verify(transaction).rollback(); // 验证调用了事务的rollback方法
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void
      getScannerAndScannerClose_ValidationConflictExceptionThrownByTransactionValidate_ShouldRollbackTransactionAndThrowCrudConflictException() // 测试方法：验证事务的validate方法抛出验证冲突异常时应该回滚事务并抛出CRUD冲突异常
          throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象

    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 匹配任意字符串、快照隔离级别、只读为true、自动提交为true的参数
    doThrow(ValidationConflictException.class).when(transaction).validate(); // 设置mock的事务对象在调用validate方法时抛出验证冲突异常

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofText("p1", "val"))
            .build(); // 指定命名空间、表名和文本类型的分区键

    TransactionCrudOperable.Scanner scanner = mock(TransactionCrudOperable.Scanner.class); // 创建事务CRUD扫描器的mock对象
    when(transaction.getScanner(scan)).thenReturn(scanner); // 设置mock的事务对象在调用getScanner方法时返回扫描器

    // Act Assert // 测试执行和断言阶段标记
    TransactionManagerCrudOperable.Scanner actual = spied.getScanner(scan); // 调用getScanner方法获取扫描器
    assertThatThrownBy(actual::close).isInstanceOf(CrudConflictException.class); // 验证调用close方法时抛出CRUD冲突异常

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证调用了begin方法
    verify(scanner).close(); // 验证调用了扫描器的close方法
    verify(transaction).rollback(); // 验证调用了事务的rollback方法
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void
      getScannerAndScannerClose_CommitConflictExceptionThrownByTransactionCommit_ShouldRollbackTransactionAndThrowCrudConflictException() // 测试方法：验证事务的commit方法抛出提交冲突异常时应该回滚事务并抛出CRUD冲突异常
          throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象

    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 匹配任意字符串、快照隔离级别、只读为true、自动提交为true的参数
    doThrow(CommitConflictException.class).when(transaction).commit(); // 设置mock的事务对象在调用commit方法时抛出提交冲突异常

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofText("p1", "val"))
            .build(); // 指定命名空间、表名和文本类型的分区键

    TransactionCrudOperable.Scanner scanner = mock(TransactionCrudOperable.Scanner.class); // 创建事务CRUD扫描器的mock对象
    when(transaction.getScanner(scan)).thenReturn(scanner); // 设置mock的事务对象在调用getScanner方法时返回扫描器

    // Act Assert // 测试执行和断言阶段标记
    TransactionManagerCrudOperable.Scanner actual = spied.getScanner(scan); // 调用getScanner方法获取扫描器
    assertThatThrownBy(actual::close).isInstanceOf(CrudConflictException.class); // 验证调用close方法时抛出CRUD冲突异常

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证调用了begin方法
    verify(scanner).close(); // 验证调用了扫描器的close方法
    verify(transaction).rollback(); // 验证调用了事务的rollback方法
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void
      getScannerAndScannerClose_UnknownTransactionStatusExceptionByTransactionCommit_ShouldThrowUnknownTransactionStatusException() // 测试方法：验证事务的commit方法抛出未知事务状态异常时应该抛出未知事务状态异常
          throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象

    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 匹配任意字符串、快照隔离级别、只读为true、自动提交为true的参数
    doThrow(UnknownTransactionStatusException.class).when(transaction).commit(); // 设置mock的事务对象在调用commit方法时抛出未知事务状态异常

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofText("p1", "val"))
            .build(); // 指定命名空间、表名和文本类型的分区键

    TransactionCrudOperable.Scanner scanner = mock(TransactionCrudOperable.Scanner.class); // 创建事务CRUD扫描器的mock对象
    when(transaction.getScanner(scan)).thenReturn(scanner); // 设置mock的事务对象在调用getScanner方法时返回扫描器

    // Act Assert // 测试执行和断言阶段标记
    TransactionManagerCrudOperable.Scanner actual = spied.getScanner(scan); // 调用getScanner方法获取扫描器
    assertThatThrownBy(actual::close).isInstanceOf(UnknownTransactionStatusException.class); // 验证调用close方法时抛出未知事务状态异常

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证调用了begin方法
    verify(scanner).close(); // 验证调用了扫描器的close方法
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void
      getScannerAndScannerClose_CommitExceptionThrownByTransactionCommit_ShouldRollbackTransactionAndThrowCrudException() // 测试方法：验证事务的commit方法抛出提交异常时应该回滚事务并抛出CRUD异常
          throws TransactionException { // 方法可能抛出事务异常
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象

    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 匹配任意字符串、快照隔离级别、只读为true、自动提交为true的参数
    doThrow(CommitException.class).when(transaction).commit(); // 设置mock的事务对象在调用commit方法时抛出提交异常

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofText("p1", "val"))
            .build(); // 指定命名空间、表名和文本类型的分区键

    TransactionCrudOperable.Scanner scanner = mock(TransactionCrudOperable.Scanner.class); // 创建事务CRUD扫描器的mock对象
    when(transaction.getScanner(scan)).thenReturn(scanner); // 设置mock的事务对象在调用getScanner方法时返回扫描器

    // Act Assert // 测试执行和断言阶段标记
    TransactionManagerCrudOperable.Scanner actual = spied.getScanner(scan); // 调用getScanner方法获取扫描器
    assertThatThrownBy(actual::close).isInstanceOf(CrudException.class); // 验证调用close方法时抛出CRUD异常

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证调用了begin方法
    verify(scanner).close(); // 验证调用了扫描器的close方法
    verify(transaction).rollback(); // 验证调用了事务的rollback方法
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void put_ShouldPut() throws TransactionException { // 测试方法：验证put方法能够正常执行
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象

    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 匹配任意字符串、快照隔离级别、只读为false、自动提交为true的参数

    Put put = // 创建Put操作对象
        Put.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("pk", 0))
            .intValue("col", 0)
            .build(); // 指定命名空间、表名、分区键和整数值列

    // Act // 测试执行阶段标记
    spied.put(put); // 调用put方法执行插入或更新操作

    // Assert // 测试断言阶段标记
    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 验证调用了begin方法
    verify(transaction).put(put); // 验证调用了事务的put方法
    verify(transaction).prepare(); // 验证调用了事务的prepare方法
    verify(transaction).validate(); // 验证调用了事务的validate方法
    verify(transaction).commit(); // 验证调用了事务的commit方法
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void put_MultiplePutsGiven_ShouldPut() throws TransactionException { // 测试方法：验证批量put方法能够正常执行
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象

    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 匹配任意字符串、快照隔离级别、只读为false、自动提交为true的参数

    List<Put> puts = // 创建Put操作列表
        Arrays.asList(
            Put.newBuilder()
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt("pk", 0))
                .intValue("col", 0)
                .build(), // 第一个Put操作
            Put.newBuilder()
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt("pk", 1))
                .intValue("col", 1)
                .build(), // 第二个Put操作
            Put.newBuilder()
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt("pk", 2))
                .intValue("col", 2)
                .build()); // 第三个Put操作
    // Act // 测试执行阶段标记
    spied.put(puts); // 调用批量put方法执行插入或更新操作

    // Assert // 测试断言阶段标记
    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 验证调用了begin方法
    verify(transaction).put(puts); // 验证调用了事务的批量put方法
    verify(transaction).prepare(); // 验证调用了事务的prepare方法
    verify(transaction).validate(); // 验证调用了事务的validate方法
    verify(transaction).commit(); // 验证调用了事务的commit方法
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void insert_ShouldInsert() throws TransactionException { // 测试方法：验证insert方法能够正常执行
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象

    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 匹配任意字符串、快照隔离级别、只读为false、自动提交为true的参数

    Insert insert = // 创建Insert操作对象
        Insert.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("pk", 0))
            .intValue("col", 0)
            .build(); // 指定命名空间、表名、分区键和整数值列

    // Act // 测试执行阶段标记
    spied.insert(insert); // 调用insert方法执行插入操作

    // Assert // 测试断言阶段标记
    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 验证调用了begin方法
    verify(transaction).insert(insert); // 验证调用了事务的insert方法
    verify(transaction).prepare(); // 验证调用了事务的prepare方法
    verify(transaction).validate(); // 验证调用了事务的validate方法
    verify(transaction).commit(); // 验证调用了事务的commit方法
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void upsert_ShouldUpsert() throws TransactionException { // 测试方法：验证upsert方法能够正常执行
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象

    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 匹配任意字符串、快照隔离级别、只读为false、自动提交为true的参数

    Upsert upsert = // 创建Upsert操作对象
        Upsert.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("pk", 0))
            .intValue("col", 0)
            .build(); // 指定命名空间、表名、分区键和整数值列

    // Act // 测试执行阶段标记
    spied.upsert(upsert); // 调用upsert方法执行插入或更新操作

    // Assert // 测试断言阶段标记
    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 验证调用了begin方法
    verify(transaction).upsert(upsert); // 验证调用了事务的upsert方法
    verify(transaction).prepare(); // 验证调用了事务的prepare方法
    verify(transaction).validate(); // 验证调用了事务的validate方法
    verify(transaction).commit(); // 验证调用了事务的commit方法
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void update_ShouldUpdate() throws TransactionException { // 测试方法：验证update方法能够正常执行
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象

    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 匹配任意字符串、快照隔离级别、只读为false、自动提交为true的参数

    Update update = // 创建Update操作对象
        Update.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("pk", 0))
            .intValue("col", 0)
            .build(); // 指定命名空间、表名、分区键和整数值列

    // Act // 测试执行阶段标记
    spied.update(update); // 调用update方法执行更新操作

    // Assert // 测试断言阶段标记
    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 验证调用了begin方法
    verify(transaction).update(update); // 验证调用了事务的update方法
    verify(transaction).prepare(); // 验证调用了事务的prepare方法
    verify(transaction).validate(); // 验证调用了事务的validate方法
    verify(transaction).commit(); // 验证调用了事务的commit方法
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void delete_ShouldDelete() throws TransactionException { // 测试方法：验证delete方法能够正常执行
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象

    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 匹配任意字符串、快照隔离级别、只读为false、自动提交为true的参数

    Delete delete = // 创建Delete操作对象
        Delete.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("pk", 0)).build(); // 指定命名空间、表名和分区键

    // Act // 测试执行阶段标记
    spied.delete(delete); // 调用delete方法执行删除操作

    // Assert // 测试断言阶段标记
    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 验证调用了begin方法
    verify(transaction).delete(delete); // 验证调用了事务的delete方法
    verify(transaction).prepare(); // 验证调用了事务的prepare方法
    verify(transaction).validate(); // 验证调用了事务的validate方法
    verify(transaction).commit(); // 验证调用了事务的commit方法
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void delete_MultipleDeletesGiven_ShouldDelete() throws TransactionException { // 测试方法：验证批量delete方法能够正常执行
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象

    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 匹配任意字符串、快照隔离级别、只读为false、自动提交为true的参数

    List<Delete> deletes = // 创建Delete操作列表
        Arrays.asList(
            Delete.newBuilder()
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt("pk", 0))
                .build(), // 第一个Delete操作
            Delete.newBuilder()
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt("pk", 1))
                .build(), // 第二个Delete操作
            Delete.newBuilder()
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt("pk", 2))
                .build()); // 第三个Delete操作
    // Act // 测试执行阶段标记
    spied.delete(deletes); // 调用批量delete方法执行删除操作

    // Assert // 测试断言阶段标记
    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 验证调用了begin方法
    verify(transaction).delete(deletes); // 验证调用了事务的批量delete方法
    verify(transaction).prepare(); // 验证调用了事务的prepare方法
    verify(transaction).validate(); // 验证调用了事务的validate方法
    verify(transaction).commit(); // 验证调用了事务的commit方法
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void mutate_ShouldMutate() throws TransactionException { // 测试方法：验证mutate方法能够正常执行
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象

    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 匹配任意字符串、快照隔离级别、只读为false、自动提交为true的参数

    List<Mutation> mutations = // 创建变更操作列表，包含多种类型的操作
        Arrays.asList(
            Put.newBuilder()
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt("pk", 0))
                .intValue("col", 0)
                .build(), // Put操作
            Insert.newBuilder()
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt("pk", 1))
                .intValue("col", 1)
                .build(), // Insert操作
            Upsert.newBuilder()
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt("pk", 2))
                .intValue("col", 2)
                .build(), // Upsert操作
            Update.newBuilder()
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt("pk", 3))
                .intValue("col", 3)
                .build(), // Update操作
            Delete.newBuilder()
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt("pk", 4))
                .build()); // Delete操作

    // Act // 测试执行阶段标记
    spied.mutate(mutations); // 调用mutate方法执行多种类型的变更操作

    // Assert // 测试断言阶段标记
    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 验证调用了begin方法
    verify(transaction).mutate(mutations); // 验证调用了事务的mutate方法
    verify(transaction).prepare(); // 验证调用了事务的prepare方法
    verify(transaction).validate(); // 验证调用了事务的validate方法
    verify(transaction).commit(); // 验证调用了事务的commit方法
  }

  @Test // JUnit5注解：标记这是一个测试方法
  public void batch_ShouldBatch() throws TransactionException { // 测试方法：验证batch方法能够正常执行
    // Arrange // 测试准备阶段标记
    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建两阶段提交事务的mock对象

    TwoPhaseConsensusCommitManager spied = spy(manager); // 对manager对象进行spy
    doReturn(transaction) // 设置spy的manager对象在调用begin方法时返回mock的事务对象
        .when(spied)
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 匹配任意字符串、快照隔离级别、只读为true、自动提交为true的参数

    @SuppressWarnings("unchecked") // 抑制未检查的类型转换警告
    List<Operation> operations = mock(List.class); // 创建操作列表的mock对象

    @SuppressWarnings("unchecked") // 抑制未检查的类型转换警告
    List<CrudOperable.BatchResult> batchResults = mock(List.class); // 创建批量结果列表的mock对象

    when(transaction.batch(operations)).thenReturn(batchResults); // 设置mock的事务对象在调用batch方法时返回批量结果

    // Act // 测试执行阶段标记
    List<CrudOperable.BatchResult> actual = spied.batch(operations); // 调用batch方法执行批量操作

    // Assert // 测试断言阶段标记
    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证调用了begin方法
    verify(transaction).batch(operations); // 验证调用了事务的batch方法
    verify(transaction).prepare(); // 验证调用了事务的prepare方法
    verify(transaction).validate(); // 验证调用了事务的validate方法
    verify(transaction).commit(); // 验证调用了事务的commit方法
    assertThat(actual).isEqualTo(batchResults); // 验证返回的批量结果与期望的结果一致
  }
} // 测试类结束