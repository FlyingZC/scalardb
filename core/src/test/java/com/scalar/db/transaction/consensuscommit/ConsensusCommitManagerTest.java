package com.scalar.db.transaction.consensuscommit; // 基于共识提交协议的分布式事务管理器测试类，用于测试ConsensusCommitManager的各种功能

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库，用于断言测试结果
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ异常断言方法，用于验证抛出的异常
import static org.mockito.ArgumentMatchers.any; // 导入Mockito参数匹配器，用于匹配任意参数
import static org.mockito.ArgumentMatchers.anyString; // 导入Mockito参数匹配器，用于匹配任意字符串
import static org.mockito.ArgumentMatchers.eq; // 导入Mockito参数匹配器，用于匹配特定值
import static org.mockito.Mockito.doReturn; // 导入Mockito方法，用于设置mock对象的返回值
import static org.mockito.Mockito.doThrow; // 导入Mockito方法，用于设置mock对象抛出异常
import static org.mockito.Mockito.mock; // 导入Mockito方法，用于创建mock对象
import static org.mockito.Mockito.never; // 导入Mockito验证方法，用于验证方法从未被调用
import static org.mockito.Mockito.spy; // 导入Mockito方法，用于创建spy对象（部分模拟）
import static org.mockito.Mockito.verify; // 导入Mockito验证方法，用于验证方法调用
import static org.mockito.Mockito.when; // 导入Mockito方法，用于设置mock对象的行为

import com.scalar.db.api.CrudOperable; // 导入CRUD操作接口
import com.scalar.db.api.Delete; // 导入删除操作类
import com.scalar.db.api.DistributedStorage; // 导入分布式存储接口
import com.scalar.db.api.DistributedStorageAdmin; // 导入分布式存储管理接口
import com.scalar.db.api.DistributedTransaction; // 导入分布式事务接口
import com.scalar.db.api.DistributedTransactionManager; // 导入分布式事务管理器接口
import com.scalar.db.api.Get; // 导入获取操作类
import com.scalar.db.api.Insert; // 导入插入操作类
import com.scalar.db.api.Mutation; // 导入变更操作基类
import com.scalar.db.api.Operation; // 导入操作基类
import com.scalar.db.api.Put; // 导入放置操作类
import com.scalar.db.api.Result; // 导入结果类
import com.scalar.db.api.Scan; // 导入扫描操作类
import com.scalar.db.api.TransactionCrudOperable; // 导入事务CRUD操作接口
import com.scalar.db.api.TransactionManagerCrudOperable; // 导入事务管理器CRUD操作接口
import com.scalar.db.api.TransactionState; // 导入事务状态枚举
import com.scalar.db.api.Update; // 导入更新操作类
import com.scalar.db.api.Upsert; // 导入插入或更新操作类
import com.scalar.db.common.ActiveTransactionManagedDistributedTransactionManager; // 导入活跃事务管理的分布式事务管理器
import com.scalar.db.common.DecoratedDistributedTransaction; // 导入装饰器模式的分布式事务
import com.scalar.db.common.ReadOnlyDistributedTransaction; // 导入只读分布式事务
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类
import com.scalar.db.exception.transaction.CommitConflictException; // 导入提交冲突异常
import com.scalar.db.exception.transaction.CommitException; // 导入提交异常
import com.scalar.db.exception.transaction.CrudConflictException; // 导入CRUD冲突异常
import com.scalar.db.exception.transaction.CrudException; // 导入CRUD异常
import com.scalar.db.exception.transaction.TransactionException; // 导入事务异常基类
import com.scalar.db.exception.transaction.TransactionNotFoundException; // 导入事务未找到异常
import com.scalar.db.exception.transaction.UnknownTransactionStatusException; // 导入未知事务状态异常
import com.scalar.db.io.Key; // 导入键类
import com.scalar.db.transaction.consensuscommit.Coordinator.State; // 导入协调器状态类
import com.scalar.db.transaction.consensuscommit.CoordinatorGroupCommitter.CoordinatorGroupCommitKeyManipulator; // 导入协调器组提交键操作器
import java.util.Arrays; // 导入数组工具类
import java.util.Collections; // 导入集合工具类
import java.util.Iterator; // 导入迭代器接口
import java.util.List; // 导入列表接口
import java.util.Optional; // 导入Optional类，用于可能为空的值
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5测试前执行注解
import org.junit.jupiter.api.Test; // 导入JUnit5测试方法注解
import org.mockito.Mock; // 导入Mockito的Mock注解
import org.mockito.MockitoAnnotations; // 导入Mockito注解初始化类

public class ConsensusCommitManagerTest { // ConsensusCommitManager的单元测试类，测试基于共识提交的分布式事务管理器的各种行为和边界情况
  private static final String ANY_TX_ID = "any_id"; // 定义一个常量，用于测试中的任意事务ID

  @Mock private DistributedStorage storage; // 使用Mockito创建的分布式存储模拟对象，用于测试
  @Mock private DistributedStorageAdmin admin; // 使用Mockito创建的分布式存储管理模拟对象，用于测试
  @Mock private ConsensusCommitConfig consensusCommitConfig; // 使用Mockito创建的共识提交配置模拟对象，用于测试
  @Mock private DatabaseConfig databaseConfig; // 使用Mockito创建的数据库配置模拟对象，用于测试
  @Mock private Coordinator coordinator; // 使用Mockito创建的协调器模拟对象，用于管理事务协调
  @Mock private ParallelExecutor parallelExecutor; // 使用Mockito创建的并行执行器模拟对象，用于并行执行操作
  @Mock private RecoveryExecutor recoveryExecutor; // 使用Mockito创建的恢复执行器模拟对象，用于事务恢复
  @Mock private CrudHandler crud; // 使用Mockito创建的CRUD处理器模拟对象，用于处理CRUD操作
  @Mock private CommitHandler commit; // 使用Mockito创建的提交处理器模拟对象，用于处理事务提交

  private ConsensusCommitManager manager; // 声明被测试的ConsensusCommitManager实例

  @BeforeEach // 在每个测试方法执行前运行，用于初始化测试环境
  public void setUp() throws Exception { // 测试设置方法，初始化所有模拟对象和管理器实例
    MockitoAnnotations.openMocks(this).close(); // 初始化所有使用@Mock注解的字段

    manager = // 创建ConsensusCommitManager实例，注入所有依赖的模拟对象
        new ConsensusCommitManager( // 调用构造函数创建管理器实例
            storage, // 注入分布式存储模拟对象
            admin, // 注入分布式存储管理模拟对象
            consensusCommitConfig, // 注入共识提交配置模拟对象
            databaseConfig, // 注入数据库配置模拟对象
            coordinator, // 注入协调器模拟对象
            parallelExecutor, // 注入并行执行器模拟对象
            recoveryExecutor, // 注入恢复执行器模拟对象
            crud, // 注入CRUD处理器模拟对象
            commit, // 注入提交处理器模拟对象
            Isolation.SNAPSHOT, // 设置隔离级别为快照隔离
            null); // 组提交器为null，表示不使用组提交功能
  }

  @Test // 标记为测试方法
  public void begin_NoArgumentGiven_ReturnConsensusCommitWithSomeTxIdAndSnapshotIsolation() { // 测试方法：验证无参数调用begin()方法时，返回具有自动生成的事务ID和快照隔离级别的ConsensusCommit事务对象
    // Arrange // 准备阶段：设置测试所需的数据和对象

    // Act // 执行阶段：调用被测试的方法
    ConsensusCommit transaction = (ConsensusCommit) manager.begin(); // 调用begin()方法开始一个新事务，并强制转换为ConsensusCommit类型

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(transaction.getTransactionContext().transactionId).isNotNull(); // 验证事务ID不为空，确保自动生成了事务ID
    assertThat(transaction.getTransactionContext().isolation).isEqualTo(Isolation.SNAPSHOT); // 验证隔离级别为快照隔离
    assertThat(transaction.getTransactionContext().readOnly).isFalse(); // 验证事务不是只读模式
    assertThat(transaction.getCrudHandler()).isEqualTo(crud); // 验证CRUD处理器与注入的模拟对象相同
    assertThat(transaction.getCommitHandler()).isEqualTo(commit); // 验证提交处理器与注入的模拟对象相同
  }

  @Test // 标记为测试方法
  public void begin_TxIdGiven_ReturnWithSpecifiedTxIdAndSnapshotIsolation() { // 测试方法：验证指定事务ID调用begin()方法时，返回具有指定事务ID和快照隔离级别的ConsensusCommit事务对象
    // Arrange // 准备阶段：设置测试所需的数据和对象

    // Act // 执行阶段：调用被测试的方法
    ConsensusCommit transaction = (ConsensusCommit) manager.begin(ANY_TX_ID); // 调用begin()方法开始一个新事务，使用指定的事务ID

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(transaction.getTransactionContext().transactionId).isEqualTo(ANY_TX_ID); // 验证事务ID与指定的ID相同
    assertThat(transaction.getTransactionContext().isolation).isEqualTo(Isolation.SNAPSHOT); // 验证隔离级别为快照隔离
    assertThat(transaction.getTransactionContext().readOnly).isFalse(); // 验证事务不是只读模式
    assertThat(transaction.getCrudHandler()).isEqualTo(crud); // 验证CRUD处理器与注入的模拟对象相同
    assertThat(transaction.getCommitHandler()).isEqualTo(commit); // 验证提交处理器与注入的模拟对象相同
  }

  @Test // 标记为测试方法
  public void // 测试方法：验证在启用组提交功能的情况下，指定事务ID调用begin()方法时，返回具有完整键（包含父键）和快照隔离级别的ConsensusCommit事务对象
      begin_TxIdGivenWithGroupCommitter_ReturnWithSpecifiedTxIdWithParentIdAndSnapshotIsolation() { // 测试组提交场景下的事务开始功能
    // Arrange // 准备阶段：设置测试所需的数据和对象
    CoordinatorGroupCommitKeyManipulator keyManipulator = // 创建组提交键操作器，用于生成和管理组提交的键
        new CoordinatorGroupCommitKeyManipulator(); // 实例化键操作器
    CoordinatorGroupCommitter groupCommitter = mock(CoordinatorGroupCommitter.class); // 创建组提交器的模拟对象
    String parentKey = keyManipulator.generateParentKey(); // 生成父键，用于组织多个事务到一个组
    String fullKey = keyManipulator.fullKey(parentKey, ANY_TX_ID); // 生成完整键，包含父键和事务ID
    doReturn(fullKey).when(groupCommitter).reserve(anyString()); // 设置模拟行为：当调用reserve方法时返回完整键
    ConsensusCommitManager managerWithGroupCommit = // 创建启用了组提交功能的事务管理器
        new ConsensusCommitManager( // 调用构造函数创建管理器实例
            storage, // 注入分布式存储模拟对象
            admin, // 注入分布式存储管理模拟对象
            consensusCommitConfig, // 注入共识提交配置模拟对象
            databaseConfig, // 注入数据库配置模拟对象
            coordinator, // 注入协调器模拟对象
            parallelExecutor, // 注入并行执行器模拟对象
            recoveryExecutor, // 注入恢复执行器模拟对象
            crud, // 注入CRUD处理器模拟对象
            commit, // 注入提交处理器模拟对象
            Isolation.SNAPSHOT, // 设置隔离级别为快照隔离
            groupCommitter); // 注入组提交器模拟对象

    // Act // 执行阶段：调用被测试的方法
    ConsensusCommit transaction = (ConsensusCommit) managerWithGroupCommit.begin(ANY_TX_ID); // 调用begin()方法开始一个新事务，使用指定的事务ID

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(transaction.getTransactionContext().transactionId).isEqualTo(fullKey); // 验证事务ID为完整键（包含父键）
    assertThat(transaction.getTransactionContext().isolation).isEqualTo(Isolation.SNAPSHOT); // 验证隔离级别为快照隔离
    assertThat(transaction.getTransactionContext().readOnly).isFalse(); // 验证事务不是只读模式
    assertThat(transaction.getCrudHandler()).isEqualTo(crud); // 验证CRUD处理器与注入的模拟对象相同
    assertThat(transaction.getCommitHandler()).isEqualTo(commit); // 验证提交处理器与注入的模拟对象相同
    assertThat(keyManipulator.isFullKey(transaction.getId())).isTrue(); // 验证事务ID是完整键格式
    verify(groupCommitter).reserve(ANY_TX_ID); // 验证组提交器的reserve方法被调用
  }

  @Test // 标记为测试方法
  public void // 测试方法：验证在启用组提交功能的情况下，指定事务ID调用beginReadOnly()方法时，返回具有指定事务ID和快照隔离级别的只读事务对象
      beginReadOnly_TxIdGivenWithGroupCommitter_ReturnWithSpecifiedTxIdAndSnapshotIsolation() { // 测试组提交场景下的只读事务开始功能
    // Arrange // 准备阶段：设置测试所需的数据和对象
    CoordinatorGroupCommitKeyManipulator keyManipulator = // 创建组提交键操作器，用于生成和管理组提交的键
        new CoordinatorGroupCommitKeyManipulator(); // 实例化键操作器
    CoordinatorGroupCommitter groupCommitter = mock(CoordinatorGroupCommitter.class); // 创建组提交器的模拟对象
    ConsensusCommitManager managerWithGroupCommit = // 创建启用了组提交功能的事务管理器
        new ConsensusCommitManager( // 调用构造函数创建管理器实例
            storage, // 注入分布式存储模拟对象
            admin, // 注入分布式存储管理模拟对象
            consensusCommitConfig, // 注入共识提交配置模拟对象
            databaseConfig, // 注入数据库配置模拟对象
            coordinator, // 注入协调器模拟对象
            parallelExecutor, // 注入并行执行器模拟对象
            recoveryExecutor, // 注入恢复执行器模拟对象
            crud, // 注入CRUD处理器模拟对象
            commit, // 注入提交处理器模拟对象
            Isolation.SNAPSHOT, // 设置隔离级别为快照隔离
            groupCommitter); // 注入组提交器模拟对象

    // Act // 执行阶段：调用被测试的方法
    ConsensusCommit transaction = // 调用beginReadOnly()方法开始一个只读事务
        (ConsensusCommit) // 强制转换为ConsensusCommit类型
            ((DecoratedDistributedTransaction) managerWithGroupCommit.beginReadOnly(ANY_TX_ID)) // 获取装饰器包装的事务对象
                .getOriginalTransaction(); // 从装饰器中提取原始的事务对象

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(transaction.getTransactionContext().transactionId).isEqualTo(ANY_TX_ID); // 验证事务ID与指定的ID相同
    assertThat(transaction.getTransactionContext().isolation).isEqualTo(Isolation.SNAPSHOT); // 验证隔离级别为快照隔离
    assertThat(transaction.getTransactionContext().readOnly).isTrue(); // 验证事务是只读模式
    assertThat(transaction.getCrudHandler()).isEqualTo(crud); // 验证CRUD处理器与注入的模拟对象相同
    assertThat(transaction.getCommitHandler()).isEqualTo(commit); // 验证提交处理器与注入的模拟对象相同
    assertThat(keyManipulator.isFullKey(transaction.getId())).isFalse(); // 验证事务ID不是完整键格式（只读事务不参与组提交）
    verify(groupCommitter, never()).reserve(ANY_TX_ID); // 验证组提交器的reserve方法从未被调用（只读事务不需要组提交）
  }

  @Test // 标记为测试方法
  public void begin_CalledTwice_ShouldReturnTransactionsWithSharedHandlers() { // 测试方法：验证连续两次调用begin()方法时，返回的事务对象共享相同的处理器，但事务ID不同
    // Arrange // 准备阶段：设置测试所需的数据和对象

    // Act // 执行阶段：调用被测试的方法
    ConsensusCommit transaction1 = (ConsensusCommit) manager.begin(); // 第一次调用begin()方法创建事务1
    ConsensusCommit transaction2 = (ConsensusCommit) manager.begin(); // 第二次调用begin()方法创建事务2

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(transaction1.getCrudHandler()).isSameAs(transaction2.getCrudHandler()); // 验证两个事务共享同一个CRUD处理器实例
    assertThat(transaction1.getCommitHandler()).isSameAs(transaction2.getCommitHandler()); // 验证两个事务共享同一个提交处理器实例
    assertThat(transaction1.getTransactionContext()) // 验证两个事务的事务上下文
        .isNotSameAs(transaction2.getTransactionContext()); // 不是同一个实例（每个事务有独立的上下文）
    assertThat(transaction1.getId()).isNotEqualTo(transaction2.getId()); // 验证两个事务的事务ID不同
  }

  @Test // 标记为测试方法
  public void begin_CalledTwiceWithSameTxId_ThrowTransactionException() // 测试方法：验证使用相同的事务ID两次调用begin()方法时，抛出TransactionException异常
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransactionManager manager = // 创建活跃事务管理的分布式事务管理器
        new ActiveTransactionManagedDistributedTransactionManager(this.manager, -1); // 包装ConsensusCommitManager，添加活跃事务管理功能，-1表示无限超时

    // Act Assert // 执行和断言阶段：验证方法调用时抛出预期的异常
    manager.begin(ANY_TX_ID); // 第一次调用begin()方法，使用指定的事务ID
    assertThatThrownBy(() -> manager.begin(ANY_TX_ID)).isInstanceOf(TransactionException.class); // 验证第二次使用相同ID调用begin()方法时抛出TransactionException异常
  }

  @Test // 标记为测试方法
  public void // 测试方法：验证无参数调用beginReadOnly()方法时，返回具有自动生成的事务ID、快照隔离级别和只读模式的ConsensusCommit事务对象
      beginReadOnly_NoArgumentGiven_ReturnConsensusCommitWithSomeTxIdAndSnapshotIsolationInReadOnlyMode() { // 测试只读事务的自动创建功能
    // Arrange // 准备阶段：设置测试所需的数据和对象
    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用

    // Act // 执行阶段：调用被测试的方法
    DistributedTransaction transaction = spied.beginReadOnly(); // 调用beginReadOnly()方法开始一个只读事务

    // Assert // 断言阶段：验证执行结果是否符合预期
    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(false)); // 验证begin()方法被调用，参数为任意字符串、快照隔离、只读模式、非单次CRUD操作

    assertThat(transaction).isInstanceOf(ReadOnlyDistributedTransaction.class); // 验证返回的事务对象是ReadOnlyDistributedTransaction类型
  }

  @Test // 标记为测试方法
  public void beginReadOnly_TxIdGiven_ReturnWithSpecifiedTxIdAndSnapshotIsolationInReadOnlyMode() { // 测试方法：验证指定事务ID调用beginReadOnly()方法时，返回具有指定事务ID、快照隔离级别和只读模式的ConsensusCommit事务对象
    // Arrange // 准备阶段：设置测试所需的数据和对象
    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用

    // Act // 执行阶段：调用被测试的方法
    DistributedTransaction transaction = spied.beginReadOnly(ANY_TX_ID); // 调用beginReadOnly()方法开始一个只读事务，使用指定的事务ID

    // Assert // 断言阶段：验证执行结果是否符合预期
    verify(spied).begin(eq(ANY_TX_ID), eq(Isolation.SNAPSHOT), eq(true), eq(false)); // 验证begin()方法被调用，参数为指定的事务ID、快照隔离、只读模式、非单次CRUD操作

    assertThat(transaction).isInstanceOf(ReadOnlyDistributedTransaction.class); // 验证返回的事务对象是ReadOnlyDistributedTransaction类型
  }

  @Test // 标记为测试方法
  public void start_NoArgumentGiven_ReturnConsensusCommitWithSomeTxIdAndSnapshotIsolation() // 测试方法：验证无参数调用start()方法时，返回具有自动生成的事务ID和快照隔离级别的ConsensusCommit事务对象
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象

    // Act // 执行阶段：调用被测试的方法
    ConsensusCommit transaction = (ConsensusCommit) manager.start(); // 调用start()方法开始一个新事务

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(transaction.getTransactionContext().transactionId).isNotNull(); // 验证事务ID不为空，确保自动生成了事务ID
    assertThat(transaction.getTransactionContext().isolation).isEqualTo(Isolation.SNAPSHOT); // 验证隔离级别为快照隔离
    assertThat(transaction.getTransactionContext().readOnly).isFalse(); // 验证事务不是只读模式
    assertThat(transaction.getCrudHandler()).isEqualTo(crud); // 验证CRUD处理器与注入的模拟对象相同
    assertThat(transaction.getCommitHandler()).isEqualTo(commit); // 验证提交处理器与注入的模拟对象相同
  }

  @Test // 标记为测试方法
  public void start_TxIdGiven_ReturnWithSpecifiedTxIdAndSnapshotIsolation() // 测试方法：验证指定事务ID调用start()方法时，返回具有指定事务ID和快照隔离级别的ConsensusCommit事务对象
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象

    // Act // 执行阶段：调用被测试的方法
    ConsensusCommit transaction = (ConsensusCommit) manager.start(ANY_TX_ID); // 调用start()方法开始一个新事务，使用指定的事务ID

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(transaction.getTransactionContext().transactionId).isEqualTo(ANY_TX_ID); // 验证事务ID与指定的ID相同
    assertThat(transaction.getTransactionContext().isolation).isEqualTo(Isolation.SNAPSHOT); // 验证隔离级别为快照隔离
    assertThat(transaction.getTransactionContext().readOnly).isFalse(); // 验证事务不是只读模式
    assertThat(transaction.getCrudHandler()).isEqualTo(crud); // 验证CRUD处理器与注入的模拟对象相同
    assertThat(transaction.getCommitHandler()).isEqualTo(commit); // 验证提交处理器与注入的模拟对象相同
  }

  @Test // 标记为测试方法
  public void start_SerializableGiven_ReturnConsensusCommitWithSomeTxIdAndSerializable() { // 测试方法：验证指定可序列化隔离级别调用start()方法时，返回具有自动生成的事务ID和可序列化隔离级别的ConsensusCommit事务对象
    // Arrange // 准备阶段：设置测试所需的数据和对象

    // Act // 执行阶段：调用被测试的方法
    ConsensusCommit transaction = // 调用start()方法开始一个新事务，使用可序列化隔离级别
        (ConsensusCommit) manager.start(com.scalar.db.api.Isolation.SERIALIZABLE); // 强制转换为ConsensusCommit类型

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(transaction.getTransactionContext().transactionId).isNotNull(); // 验证事务ID不为空，确保自动生成了事务ID
    assertThat(transaction.getTransactionContext().isolation).isEqualTo(Isolation.SERIALIZABLE); // 验证隔离级别为可序列化
    assertThat(transaction.getTransactionContext().readOnly).isFalse(); // 验证事务不是只读模式
    assertThat(transaction.getCrudHandler()).isEqualTo(crud); // 验证CRUD处理器与注入的模拟对象相同
    assertThat(transaction.getCommitHandler()).isEqualTo(commit); // 验证提交处理器与注入的模拟对象相同
  }

  @Test // 标记为测试方法
  public void start_NullIsolationGiven_ThrowNullPointerExceptionException() { // 测试方法：验证传入null作为隔离级别调用start()方法时，抛出NullPointerException异常
    // Arrange // 准备阶段：设置测试所需的数据和对象

    // Act Assert // 执行和断言阶段：验证方法调用时抛出预期的异常
    assertThatThrownBy(() -> manager.start((com.scalar.db.api.Isolation) null)) // 验证传入null调用start()方法时
        .isInstanceOf(NullPointerException.class); // 抛出NullPointerException异常
  }

  @Test // 标记为测试方法
  public void start_CalledTwice_ShouldReturnTransactionsWithSharedHandlers() // 测试方法：验证连续两次调用start()方法时，返回的事务对象共享相同的处理器，但事务ID不同
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象

    // Act // 执行阶段：调用被测试的方法
    ConsensusCommit transaction1 = (ConsensusCommit) manager.start(); // 第一次调用start()方法创建事务1
    ConsensusCommit transaction2 = (ConsensusCommit) manager.start(); // 第二次调用start()方法创建事务2

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(transaction1.getCrudHandler()).isSameAs(transaction2.getCrudHandler()); // 验证两个事务共享同一个CRUD处理器实例
    assertThat(transaction1.getCommitHandler()).isSameAs(transaction2.getCommitHandler()); // 验证两个事务共享同一个提交处理器实例
    assertThat(transaction1.getTransactionContext()) // 验证两个事务的事务上下文
        .isNotSameAs(transaction2.getTransactionContext()); // 不是同一个实例（每个事务有独立的上下文）
    assertThat(transaction1.getId()).isNotEqualTo(transaction2.getId()); // 验证两个事务的事务ID不同
  }

  @Test // 标记为测试方法
  public void start_CalledTwiceWithSameTxId_ThrowTransactionException() // 测试方法：验证使用相同的事务ID两次调用start()方法时，抛出TransactionException异常
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransactionManager manager = // 创建活跃事务管理的分布式事务管理器
        new ActiveTransactionManagedDistributedTransactionManager(this.manager, -1); // 包装ConsensusCommitManager，添加活跃事务管理功能，-1表示无限超时

    // Act Assert // 执行和断言阶段：验证方法调用时抛出预期的异常
    manager.start(ANY_TX_ID); // 第一次调用start()方法，使用指定的事务ID
    assertThatThrownBy(() -> manager.start(ANY_TX_ID)).isInstanceOf(TransactionException.class); // 验证第二次使用相同ID调用start()方法时抛出TransactionException异常
  }

  @Test // 标记为测试方法
  public void // 测试方法：验证无参数调用startReadOnly()方法时，返回具有自动生成的事务ID、快照隔离级别和只读模式的ConsensusCommit事务对象
      startReadOnly_NoArgumentGiven_ReturnConsensusCommitWithSomeTxIdAndSnapshotIsolationInReadOnlyMode() // 测试只读事务的自动创建功能
          throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用

    // Act // 执行阶段：调用被测试的方法
    DistributedTransaction transaction = spied.startReadOnly(); // 调用startReadOnly()方法开始一个只读事务

    // Assert // 断言阶段：验证执行结果是否符合预期
    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(false)); // 验证begin()方法被调用，参数为任意字符串、快照隔离、只读模式、非单次CRUD操作

    assertThat(transaction).isInstanceOf(ReadOnlyDistributedTransaction.class); // 验证返回的事务对象是ReadOnlyDistributedTransaction类型
  }

  @Test // 标记为测试方法
  public void startReadOnly_TxIdGiven_ReturnWithSpecifiedTxIdAndSnapshotIsolationInReadOnlyMode() // 测试方法：验证指定事务ID调用startReadOnly()方法时，返回具有指定事务ID、快照隔离级别和只读模式的ConsensusCommit事务对象
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用

    // Act // 执行阶段：调用被测试的方法
    DistributedTransaction transaction = spied.startReadOnly(ANY_TX_ID); // 调用startReadOnly()方法开始一个只读事务，使用指定的事务ID

    // Assert // 断言阶段：验证执行结果是否符合预期
    verify(spied).begin(eq(ANY_TX_ID), eq(Isolation.SNAPSHOT), eq(true), eq(false)); // 验证begin()方法被调用，参数为指定的事务ID、快照隔离、只读模式、非单次CRUD操作

    assertThat(transaction).isInstanceOf(ReadOnlyDistributedTransaction.class); // 验证返回的事务对象是ReadOnlyDistributedTransaction类型
  }

  @Test // 标记为测试方法
  public void resume_CalledWithBegin_ReturnSameTransactionObject() throws TransactionException { // 测试方法：验证在调用begin()之后调用resume()方法时，返回相同的事务对象
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransactionManager manager = // 创建活跃事务管理的分布式事务管理器
        new ActiveTransactionManagedDistributedTransactionManager(this.manager, -1); // 包装ConsensusCommitManager，添加活跃事务管理功能，-1表示无限超时

    DistributedTransaction transaction1 = manager.begin(ANY_TX_ID); // 调用begin()方法开始一个新事务，使用指定的事务ID

    // Act // 执行阶段：调用被测试的方法
    DistributedTransaction transaction2 = manager.resume(ANY_TX_ID); // 调用resume()方法恢复指定的事务

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(transaction1).isEqualTo(transaction2); // 验证两次返回的事务对象相同
  }

  @Test // 标记为测试方法
  public void resume_CalledWithoutBegin_ThrowTransactionNotFoundException() { // 测试方法：验证在未调用begin()的情况下调用resume()方法时，抛出TransactionNotFoundException异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransactionManager manager = // 创建活跃事务管理的分布式事务管理器
        new ActiveTransactionManagedDistributedTransactionManager(this.manager, -1); // 包装ConsensusCommitManager，添加活跃事务管理功能，-1表示无限超时

    // Act Assert // 执行和断言阶段：验证方法调用时抛出预期的异常
    assertThatThrownBy(() -> manager.resume(ANY_TX_ID)) // 验证在未创建事务的情况下调用resume()方法时
        .isInstanceOf(TransactionNotFoundException.class); // 抛出TransactionNotFoundException异常
  }

  @Test // 标记为测试方法
  public void resume_CalledWithBeginAndCommit_ThrowTransactionNotFoundException() // 测试方法：验证在调用begin()和commit()之后调用resume()方法时，抛出TransactionNotFoundException异常
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransactionManager manager = // 创建活跃事务管理的分布式事务管理器
        new ActiveTransactionManagedDistributedTransactionManager(this.manager, -1); // 包装ConsensusCommitManager，添加活跃事务管理功能，-1表示无限超时

    DistributedTransaction transaction = manager.begin(ANY_TX_ID); // 调用begin()方法开始一个新事务，使用指定的事务ID
    transaction.commit(); // 提交事务

    // Act Assert // 执行和断言阶段：验证方法调用时抛出预期的异常
    assertThatThrownBy(() -> manager.resume(ANY_TX_ID)) // 验证在事务已提交的情况下调用resume()方法时
        .isInstanceOf(TransactionNotFoundException.class); // 抛出TransactionNotFoundException异常
  }

  @Test // 标记为测试方法
  public void resume_CalledWithBeginAndCommit_CommitExceptionThrown_ReturnSameTransactionObject() // 测试方法：验证在调用begin()之后调用commit()抛出CommitException异常时，调用resume()方法返回相同的事务对象
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransactionManager manager = // 创建活跃事务管理的分布式事务管理器
        new ActiveTransactionManagedDistributedTransactionManager(this.manager, -1); // 包装ConsensusCommitManager，添加活跃事务管理功能，-1表示无限超时

    doThrow(CommitException.class).when(commit).commit(any(TransactionContext.class)); // 设置模拟行为：调用commit方法时抛出CommitException异常

    DistributedTransaction transaction1 = manager.begin(ANY_TX_ID); // 调用begin()方法开始一个新事务，使用指定的事务ID
    try { // 尝试执行可能抛出异常的代码
      transaction1.commit(); // 尝试提交事务，会抛出CommitException异常
    } catch (CommitException ignored) { // 捕获CommitException异常
      // expected // 预期的异常，忽略
    }

    // Act // 执行阶段：调用被测试的方法
    DistributedTransaction transaction2 = manager.resume(ANY_TX_ID); // 调用resume()方法恢复指定的事务

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(transaction1).isEqualTo(transaction2); // 验证两次返回的事务对象相同（提交失败的事务仍然可以恢复）
  }

  @Test // 标记为测试方法
  public void resume_CalledWithBeginAndRollback_ThrowTransactionNotFoundException() // 测试方法：验证在调用begin()和rollback()之后调用resume()方法时，抛出TransactionNotFoundException异常
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransactionManager manager = // 创建活跃事务管理的分布式事务管理器
        new ActiveTransactionManagedDistributedTransactionManager(this.manager, -1); // 包装ConsensusCommitManager，添加活跃事务管理功能，-1表示无限超时

    DistributedTransaction transaction = manager.begin(ANY_TX_ID); // 调用begin()方法开始一个新事务，使用指定的事务ID
    transaction.rollback(); // 回滚事务

    // Act Assert // 执行和断言阶段：验证方法调用时抛出预期的异常
    assertThatThrownBy(() -> manager.resume(ANY_TX_ID)) // 验证在事务已回滚的情况下调用resume()方法时
        .isInstanceOf(TransactionNotFoundException.class); // 抛出TransactionNotFoundException异常
  }

  @Test // 标记为测试方法
  public void join_CalledWithBegin_ReturnSameTransactionObject() throws TransactionException { // 测试方法：验证在调用begin()之后调用join()方法时，返回相同的事务对象
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransactionManager manager = // 创建活跃事务管理的分布式事务管理器
        new ActiveTransactionManagedDistributedTransactionManager(this.manager, -1); // 包装ConsensusCommitManager，添加活跃事务管理功能，-1表示无限超时

    DistributedTransaction transaction1 = manager.begin(ANY_TX_ID); // 调用begin()方法开始一个新事务，使用指定的事务ID

    // Act // 执行阶段：调用被测试的方法
    DistributedTransaction transaction2 = manager.join(ANY_TX_ID); // 调用join()方法加入指定的事务

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(transaction1).isEqualTo(transaction2); // 验证两次返回的事务对象相同
  }

  @Test // 标记为测试方法
  public void join_CalledWithoutBegin_ThrowTransactionNotFoundException() { // 测试方法：验证在未调用begin()的情况下调用join()方法时，抛出TransactionNotFoundException异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransactionManager manager = // 创建活跃事务管理的分布式事务管理器
        new ActiveTransactionManagedDistributedTransactionManager(this.manager, -1); // 包装ConsensusCommitManager，添加活跃事务管理功能，-1表示无限超时

    // Act Assert // 执行和断言阶段：验证方法调用时抛出预期的异常
    assertThatThrownBy(() -> manager.join(ANY_TX_ID)) // 验证在未创建事务的情况下调用join()方法时
        .isInstanceOf(TransactionNotFoundException.class); // 抛出TransactionNotFoundException异常
  }

  @Test // 标记为测试方法
  public void join_CalledWithBeginAndCommit_ThrowTransactionNotFoundException() // 测试方法：验证在调用begin()和commit()之后调用join()方法时，抛出TransactionNotFoundException异常
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransactionManager manager = // 创建活跃事务管理的分布式事务管理器
        new ActiveTransactionManagedDistributedTransactionManager(this.manager, -1); // 包装ConsensusCommitManager，添加活跃事务管理功能，-1表示无限超时

    DistributedTransaction transaction = manager.begin(ANY_TX_ID); // 调用begin()方法开始一个新事务，使用指定的事务ID
    transaction.commit(); // 提交事务

    // Act Assert // 执行和断言阶段：验证方法调用时抛出预期的异常
    assertThatThrownBy(() -> manager.join(ANY_TX_ID)) // 验证在事务已提交的情况下调用join()方法时
        .isInstanceOf(TransactionNotFoundException.class); // 抛出TransactionNotFoundException异常
  }

  @Test // 标记为测试方法
  public void join_CalledWithBeginAndCommit_CommitExceptionThrown_ReturnSameTransactionObject() // 测试方法：验证在调用begin()之后调用commit()抛出CommitException异常时，调用join()方法返回相同的事务对象
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransactionManager manager = // 创建活跃事务管理的分布式事务管理器
        new ActiveTransactionManagedDistributedTransactionManager(this.manager, -1); // 包装ConsensusCommitManager，添加活跃事务管理功能，-1表示无限超时

    doThrow(CommitException.class).when(commit).commit(any(TransactionContext.class)); // 设置模拟行为：调用commit方法时抛出CommitException异常

    DistributedTransaction transaction1 = manager.begin(ANY_TX_ID); // 调用begin()方法开始一个新事务，使用指定的事务ID
    try { // 尝试执行可能抛出异常的代码
      transaction1.commit(); // 尝试提交事务，会抛出CommitException异常
    } catch (CommitException ignored) { // 捕获CommitException异常
      // expected // 预期的异常，忽略
    }

    // Act // 执行阶段：调用被测试的方法
    DistributedTransaction transaction2 = manager.join(ANY_TX_ID); // 调用join()方法加入指定的事务

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(transaction1).isEqualTo(transaction2); // 验证两次返回的事务对象相同（提交失败的事务仍然可以加入）
  }

  @Test // 标记为测试方法
  public void join_CalledWithBeginAndRollback_ThrowTransactionNotFoundException() // 测试方法：验证在调用begin()和rollback()之后调用join()方法时，抛出TransactionNotFoundException异常
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransactionManager manager = // 创建活跃事务管理的分布式事务管理器
        new ActiveTransactionManagedDistributedTransactionManager(this.manager, -1); // 包装ConsensusCommitManager，添加活跃事务管理功能，-1表示无限超时

    DistributedTransaction transaction = manager.begin(ANY_TX_ID); // 调用begin()方法开始一个新事务，使用指定的事务ID
    transaction.rollback(); // 回滚事务

    // Act Assert // 执行和断言阶段：验证方法调用时抛出预期的异常
    assertThatThrownBy(() -> manager.join(ANY_TX_ID)) // 验证在事务已回滚的情况下调用join()方法时
        .isInstanceOf(TransactionNotFoundException.class); // 抛出TransactionNotFoundException异常
  }

  @Test // 标记为测试方法
  public void check_StateReturned_ReturnTheState() throws CoordinatorException { // 测试方法：验证当协调器返回事务状态时，getState()方法返回该状态
    // Arrange // 准备阶段：设置测试所需的数据和对象
    TransactionState expected = TransactionState.COMMITTED; // 设置预期的事务状态为已提交
    when(coordinator.getState(ANY_TX_ID)).thenReturn(Optional.of(new State(ANY_TX_ID, expected))); // 设置模拟行为：调用coordinator.getState()方法时返回包含已提交状态的Optional

    // Act // 执行阶段：调用被测试的方法
    TransactionState actual = manager.getState(ANY_TX_ID); // 调用getState()方法获取指定事务的状态

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual).isEqualTo(expected); // 验证返回的事务状态与预期状态相同
  }

  @Test // 标记为测试方法
  public void check_StateIsEmpty_ReturnUnknown() throws CoordinatorException { // 测试方法：验证当协调器返回空状态时，getState()方法返回UNKNOWN状态
    // Arrange // 准备阶段：设置测试所需的数据和对象
    when(coordinator.getState(ANY_TX_ID)).thenReturn(Optional.empty()); // 设置模拟行为：调用coordinator.getState()方法时返回空的Optional

    // Act // 执行阶段：调用被测试的方法
    TransactionState actual = manager.getState(ANY_TX_ID); // 调用getState()方法获取指定事务的状态

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual).isEqualTo(TransactionState.UNKNOWN); // 验证返回的事务状态为UNKNOWN（未知状态）
  }

  @Test // 标记为测试方法
  public void check_CoordinatorExceptionThrown_ReturnUnknown() throws CoordinatorException { // 测试方法：验证当协调器抛出CoordinatorException异常时，getState()方法返回UNKNOWN状态
    // Arrange // 准备阶段：设置测试所需的数据和对象
    CoordinatorException toThrow = mock(CoordinatorException.class); // 创建协调器异常的模拟对象
    when(coordinator.getState(ANY_TX_ID)).thenThrow(toThrow); // 设置模拟行为：调用coordinator.getState()方法时抛出CoordinatorException异常

    // Act // 执行阶段：调用被测试的方法
    TransactionState actual = manager.getState(ANY_TX_ID); // 调用getState()方法获取指定事务的状态

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual).isEqualTo(TransactionState.UNKNOWN); // 验证返回的事务状态为UNKNOWN（未知状态，因为协调器异常）
  }

  @Test // 标记为测试方法
  public void rollback_CommitHandlerReturnsAborted_ShouldReturnTheState() // 测试方法：验证当提交处理器的abortState()方法返回ABORTED状态时，rollback()方法返回该状态
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    TransactionState expected = TransactionState.ABORTED; // 设置预期的事务状态为已中止
    when(commit.abortState(ANY_TX_ID)).thenReturn(expected); // 设置模拟行为：调用commit.abortState()方法时返回ABORTED状态

    // Act // 执行阶段：调用被测试的方法
    TransactionState actual = manager.rollback(ANY_TX_ID); // 调用rollback()方法回滚指定的事务

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual).isEqualTo(expected); // 验证返回的事务状态与预期状态相同
  }

  @Test // 标记为测试方法
  public void rollback_CommitHandlerReturnsCommitted_ShouldReturnTheState() // 测试方法：验证当提交处理器的abortState()方法返回COMMITTED状态时，rollback()方法返回该状态
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    TransactionState expected = TransactionState.COMMITTED; // 设置预期的事务状态为已提交
    when(commit.abortState(ANY_TX_ID)).thenReturn(expected); // 设置模拟行为：调用commit.abortState()方法时返回COMMITTED状态

    // Act // 执行阶段：调用被测试的方法
    TransactionState actual = manager.rollback(ANY_TX_ID); // 调用rollback()方法回滚指定的事务

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual).isEqualTo(expected); // 验证返回的事务状态与预期状态相同
  }

  @Test // 标记为测试方法
  public void rollback_CommitHandlerThrowsUnknownTransactionStatusException_ShouldReturnUnknown() // 测试方法：验证当提交处理器的abortState()方法抛出UnknownTransactionStatusException异常时，rollback()方法返回UNKNOWN状态
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    when(commit.abortState(ANY_TX_ID)).thenThrow(UnknownTransactionStatusException.class); // 设置模拟行为：调用commit.abortState()方法时抛出UnknownTransactionStatusException异常

    // Act // 执行阶段：调用被测试的方法
    TransactionState actual = manager.rollback(ANY_TX_ID); // 调用rollback()方法回滚指定的事务

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual).isEqualTo(TransactionState.UNKNOWN); // 验证返回的事务状态为UNKNOWN（未知状态，因为无法确定事务状态）
  }

  @Test // 标记为测试方法
  public void abort_CommitHandlerReturnsAborted_ShouldReturnTheState() throws TransactionException { // 测试方法：验证当提交处理器的abortState()方法返回ABORTED状态时，abort()方法返回该状态
    // Arrange // 准备阶段：设置测试所需的数据和对象
    TransactionState expected = TransactionState.ABORTED; // 设置预期的事务状态为已中止
    when(commit.abortState(ANY_TX_ID)).thenReturn(expected); // 设置模拟行为：调用commit.abortState()方法时返回ABORTED状态

    // Act // 执行阶段：调用被测试的方法
    TransactionState actual = manager.abort(ANY_TX_ID); // 调用abort()方法中止指定的事务

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual).isEqualTo(expected); // 验证返回的事务状态与预期状态相同
  }

  @Test // 标记为测试方法
  public void abort_CommitHandlerReturnsCommitted_ShouldReturnTheState() // 测试方法：验证当提交处理器的abortState()方法返回COMMITTED状态时，abort()方法返回该状态
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    TransactionState expected = TransactionState.COMMITTED; // 设置预期的事务状态为已提交
    when(commit.abortState(ANY_TX_ID)).thenReturn(expected); // 设置模拟行为：调用commit.abortState()方法时返回COMMITTED状态

    // Act // 执行阶段：调用被测试的方法
    TransactionState actual = manager.abort(ANY_TX_ID); // 调用abort()方法中止指定的事务

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual).isEqualTo(expected); // 验证返回的事务状态与预期状态相同
  }

  @Test // 标记为测试方法
  public void abort_CommitHandlerThrowsUnknownTransactionStatusException_ShouldReturnUnknown() // 测试方法：验证当提交处理器的abortState()方法抛出UnknownTransactionStatusException异常时，abort()方法返回UNKNOWN状态
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    when(commit.abortState(ANY_TX_ID)).thenThrow(UnknownTransactionStatusException.class); // 设置模拟行为：调用commit.abortState()方法时抛出UnknownTransactionStatusException异常

    // Act // 执行阶段：调用被测试的方法
    TransactionState actual = manager.abort(ANY_TX_ID); // 调用abort()方法中止指定的事务

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual).isEqualTo(TransactionState.UNKNOWN); // 验证返回的事务状态为UNKNOWN（未知状态，因为无法确定事务状态）
  }

  @Test // 标记为测试方法
  public void get_ShouldGet() throws TransactionException { // 测试方法：验证get()方法能够成功获取数据
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象

    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用
    doReturn(transaction) // 设置模拟行为：调用begin()方法时返回模拟的事务对象
        .when(spied) // 对spy对象进行设置
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 设置begin()方法的参数匹配条件

    Get get = // 创建Get操作对象
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("pk", 0)).build(); // 使用构建器创建Get操作，指定命名空间、表名和分区键

    Result result = mock(Result.class); // 创建结果的模拟对象
    when(transaction.get(get)).thenReturn(Optional.of(result)); // 设置模拟行为：调用transaction.get()方法时返回包含结果的Optional

    // Act // 执行阶段：调用被测试的方法
    Optional<Result> actual = spied.get(get); // 调用get()方法执行获取操作

    // Assert // 断言阶段：验证执行结果是否符合预期
    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证begin()方法被调用，参数为任意字符串、快照隔离、只读模式、单次CRUD操作
    verify(transaction).get(get); // 验证transaction.get()方法被调用
    verify(transaction).commit(); // 验证transaction.commit()方法被调用
    assertThat(actual).isEqualTo(Optional.of(result)); // 验证返回的结果与预期结果相同
  }

  @Test // 标记为测试方法
  public void get_CrudExceptionThrownByTransactionGet_ShouldThrowCrudException() // 测试方法：验证当事务的get()方法抛出CrudException异常时，get()方法抛出CrudException异常并回滚事务
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象

    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用
    doReturn(transaction) // 设置模拟行为：调用begin()方法时返回模拟的事务对象
        .when(spied) // 对spy对象进行设置
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 设置begin()方法的参数匹配条件

    Get get = // 创建Get操作对象
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("pk", 0)).build(); // 使用构建器创建Get操作，指定命名空间、表名和分区键
    when(transaction.get(get)).thenThrow(CrudException.class); // 设置模拟行为：调用transaction.get()方法时抛出CrudException异常

    // Act Assert // 执行和断言阶段：验证方法调用时抛出预期的异常
    assertThatThrownBy(() -> spied.get(get)).isInstanceOf(CrudException.class); // 验证调用get()方法时抛出CrudException异常

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证begin()方法被调用
    verify(transaction).get(get); // 验证transaction.get()方法被调用
    verify(transaction).rollback(); // 验证transaction.rollback()方法被调用（异常时回滚事务）
  }

  @Test // 标记为测试方法
  public void // 测试方法：验证当事务的commit()方法抛出CommitConflictException异常时，get()方法抛出CrudConflictException异常并回滚事务
      get_CommitConflictExceptionThrownByTransactionCommit_ShouldThrowCrudConflictException()
          throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象

    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用
    doReturn(transaction) // 设置模拟行为：调用begin()方法时返回模拟的事务对象
        .when(spied) // 对spy对象进行设置
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 设置begin()方法的参数匹配条件

    Get get = // 创建Get操作对象
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("pk", 0)).build(); // 使用构建器创建Get操作，指定命名空间、表名和分区键
    doThrow(CommitConflictException.class).when(transaction).commit(); // 设置模拟行为：调用transaction.commit()方法时抛出CommitConflictException异常

    // Act Assert // 执行和断言阶段：验证方法调用时抛出预期的异常
    assertThatThrownBy(() -> spied.get(get)).isInstanceOf(CrudConflictException.class); // 验证调用get()方法时抛出CrudConflictException异常

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证begin()方法被调用
    verify(transaction).get(get); // 验证transaction.get()方法被调用
    verify(transaction).rollback(); // 验证transaction.rollback()方法被调用（异常时回滚事务）
  }

  @Test // 标记为测试方法
  public void // 测试方法：验证当事务的commit()方法抛出UnknownTransactionStatusException异常时，get()方法抛出UnknownTransactionStatusException异常
      get_UnknownTransactionStatusExceptionThrownByTransactionCommit_ShouldThrowUnknownTransactionStatusException()
          throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象

    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用
    doReturn(transaction) // 设置模拟行为：调用begin()方法时返回模拟的事务对象
        .when(spied) // 对spy对象进行设置
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 设置begin()方法的参数匹配条件

    Get get = // 创建Get操作对象
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("pk", 0)).build(); // 使用构建器创建Get操作，指定命名空间、表名和分区键
    doThrow(UnknownTransactionStatusException.class).when(transaction).commit(); // 设置模拟行为：调用transaction.commit()方法时抛出UnknownTransactionStatusException异常

    // Act Assert // 执行和断言阶段：验证方法调用时抛出预期的异常
    assertThatThrownBy(() -> spied.get(get)).isInstanceOf(UnknownTransactionStatusException.class); // 验证调用get()方法时抛出UnknownTransactionStatusException异常

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证begin()方法被调用
    verify(transaction).get(get); // 验证transaction.get()方法被调用
    verify(transaction).commit(); // 验证transaction.commit()方法被调用（未知状态异常时不回滚，事务状态未知）
  }

  @Test // 标记为测试方法
  public void get_CommitExceptionThrownByTransactionCommit_ShouldThrowUCrudException() // 测试方法：验证当事务的commit()方法抛出CommitException异常时，get()方法抛出CrudException异常
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象

    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用
    doReturn(transaction) // 设置模拟行为：调用begin()方法时返回模拟的事务对象
        .when(spied) // 对spy对象进行设置
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 设置begin()方法的参数匹配条件

    Get get = // 创建Get操作对象
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("pk", 0)).build(); // 使用构建器创建Get操作，指定命名空间、表名和分区键
    doThrow(CommitException.class).when(transaction).commit(); // 设置模拟行为：调用transaction.commit()方法时抛出CommitException异常

    // Act Assert // 执行和断言阶段：验证方法调用时抛出预期的异常
    assertThatThrownBy(() -> spied.get(get)).isInstanceOf(CrudException.class); // 验证调用get()方法时抛出CrudException异常

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证begin()方法被调用
    verify(transaction).get(get); // 验证transaction.get()方法被调用
    verify(transaction).commit(); // 验证transaction.commit()方法被调用
  }

  @Test // 标记为测试方法
  public void scan_ShouldScan() throws TransactionException { // 测试方法：验证scan()方法能够成功扫描数据
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象

    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用
    doReturn(transaction) // 设置模拟行为：调用begin()方法时返回模拟的事务对象
        .when(spied) // 对spy对象进行设置
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 设置begin()方法的参数匹配条件

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("pk", 0)).build(); // 使用构建器创建Scan操作，指定命名空间、表名和分区键

    List<Result> results = // 创建结果列表
        Arrays.asList(mock(Result.class), mock(Result.class), mock(Result.class)); // 创建三个模拟的结果对象
    when(transaction.scan(scan)).thenReturn(results); // 设置模拟行为：调用transaction.scan()方法时返回结果列表

    // Act // 执行阶段：调用被测试的方法
    List<Result> actual = spied.scan(scan); // 调用scan()方法执行扫描操作

    // Assert // 断言阶段：验证执行结果是否符合预期
    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证begin()方法被调用，参数为任意字符串、快照隔离、只读模式、单次CRUD操作
    verify(transaction).scan(scan); // 验证transaction.scan()方法被调用
    verify(transaction).commit(); // 验证transaction.commit()方法被调用
    assertThat(actual).isEqualTo(results); // 验证返回的结果列表与预期结果相同
  }

  @Test // 标记为测试方法
  public void getScannerAndScannerOne_ShouldReturnScannerAndReturnProperResult() throws Exception { // 测试方法：验证getScanner()方法返回的扫描器能够通过one()方法正确返回单个结果
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象

    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用
    doReturn(transaction) // 设置模拟行为：调用begin()方法时返回模拟的事务对象
        .when(spied) // 对spy对象进行设置
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 设置begin()方法的参数匹配条件

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder() // 使用构建器创建Scan操作
            .namespace("ns") // 指定命名空间
            .table("tbl") // 指定表名
            .partitionKey(Key.ofText("p1", "val")) // 指定分区键
            .build(); // 构建Scan对象

    TransactionCrudOperable.Scanner scanner = mock(TransactionCrudOperable.Scanner.class); // 创建事务CRUD操作扫描器的模拟对象
    when(transaction.getScanner(scan)).thenReturn(scanner); // 设置模拟行为：调用transaction.getScanner()方法时返回模拟的扫描器

    Result result1 = mock(Result.class); // 创建第一个结果的模拟对象
    Result result2 = mock(Result.class); // 创建第二个结果的模拟对象
    Result result3 = mock(Result.class); // 创建第三个结果的模拟对象

    when(scanner.one()) // 设置模拟行为：调用scanner.one()方法时按顺序返回结果
        .thenReturn(Optional.of(result1)) // 第一次调用返回result1
        .thenReturn(Optional.of(result2)) // 第二次调用返回result2
        .thenReturn(Optional.of(result3)) // 第三次调用返回result3
        .thenReturn(Optional.empty()); // 第四次调用返回空Optional，表示没有更多结果

    // Act Assert // 执行和断言阶段：验证方法调用和返回结果
    TransactionManagerCrudOperable.Scanner actual = spied.getScanner(scan); // 调用getScanner()方法获取扫描器
    assertThat(actual.one()).hasValue(result1); // 验证第一次调用one()方法返回result1
    assertThat(actual.one()).hasValue(result2); // 验证第二次调用one()方法返回result2
    assertThat(actual.one()).hasValue(result3); // 验证第三次调用one()方法返回result3
    assertThat(actual.one()).isEmpty(); // 验证第四次调用one()方法返回空结果
    actual.close(); // 关闭扫描器

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证begin()方法被调用
    verify(transaction).commit(); // 验证transaction.commit()方法被调用
    verify(scanner).close(); // 验证scanner.close()方法被调用
  }

  @Test // 标记为测试方法
  public void getScannerAndScannerAll_ShouldReturnScannerAndReturnProperResults() throws Exception { // 测试方法：验证getScanner()方法返回的扫描器能够通过all()方法正确返回所有结果
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象

    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用
    doReturn(transaction) // 设置模拟行为：调用begin()方法时返回模拟的事务对象
        .when(spied) // 对spy对象进行设置
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 设置begin()方法的参数匹配条件

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder() // 使用构建器创建Scan操作
            .namespace("ns") // 指定命名空间
            .table("tbl") // 指定表名
            .partitionKey(Key.ofText("p1", "val")) // 指定分区键
            .build(); // 构建Scan对象

    TransactionCrudOperable.Scanner scanner = mock(TransactionCrudOperable.Scanner.class); // 创建事务CRUD操作扫描器的模拟对象
    when(transaction.getScanner(scan)).thenReturn(scanner); // 设置模拟行为：调用transaction.getScanner()方法时返回模拟的扫描器

    Result result1 = mock(Result.class); // 创建第一个结果的模拟对象
    Result result2 = mock(Result.class); // 创建第二个结果的模拟对象
    Result result3 = mock(Result.class); // 创建第三个结果的模拟对象

    when(scanner.all()) // 设置模拟行为：调用scanner.all()方法时按顺序返回结果列表
        .thenReturn(Arrays.asList(result1, result2, result3)) // 第一次调用返回包含三个结果的列表
        .thenReturn(Collections.emptyList()); // 第二次调用返回空列表，表示没有更多结果

    // Act Assert // 执行和断言阶段：验证方法调用和返回结果
    TransactionManagerCrudOperable.Scanner actual = spied.getScanner(scan); // 调用getScanner()方法获取扫描器

    List<Result> results = actual.all(); // 调用all()方法获取所有结果
    assertThat(results).containsExactly(result1, result2, result3); // 验证返回的结果列表包含预期的三个结果
    assertThat(actual.all()).isEmpty(); // 验证第二次调用all()方法返回空列表
    actual.close(); // 关闭扫描器

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证begin()方法被调用
    verify(transaction).commit(); // 验证transaction.commit()方法被调用
    verify(scanner).close(); // 验证scanner.close()方法被调用
  }

  @Test // 标记为测试方法
  public void getScannerAndScannerIterator_ShouldReturnScannerAndReturnProperResults() // 测试方法：验证getScanner()方法返回的扫描器能够通过迭代器正确返回所有结果
      throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象

    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用
    doReturn(transaction) // 设置模拟行为：调用begin()方法时返回模拟的事务对象
        .when(spied) // 对spy对象进行设置
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 设置begin()方法的参数匹配条件

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder() // 使用构建器创建Scan操作
            .namespace("ns") // 指定命名空间
            .table("tbl") // 指定表名
            .partitionKey(Key.ofText("p1", "val")) // 指定分区键
            .build(); // 构建Scan对象

    TransactionCrudOperable.Scanner scanner = mock(TransactionCrudOperable.Scanner.class); // 创建事务CRUD操作扫描器的模拟对象
    when(transaction.getScanner(scan)).thenReturn(scanner); // 设置模拟行为：调用transaction.getScanner()方法时返回模拟的扫描器

    Result result1 = mock(Result.class); // 创建第一个结果的模拟对象
    Result result2 = mock(Result.class); // 创建第二个结果的模拟对象
    Result result3 = mock(Result.class); // 创建第三个结果的模拟对象

    when(scanner.one()) // 设置模拟行为：调用scanner.one()方法时按顺序返回结果
        .thenReturn(Optional.of(result1)) // 第一次调用返回result1
        .thenReturn(Optional.of(result2)) // 第二次调用返回result2
        .thenReturn(Optional.of(result3)) // 第三次调用返回result3
        .thenReturn(Optional.empty()); // 第四次调用返回空Optional，表示没有更多结果

    // Act Assert // 执行和断言阶段：验证方法调用和返回结果
    TransactionManagerCrudOperable.Scanner actual = spied.getScanner(scan); // 调用getScanner()方法获取扫描器

    Iterator<Result> iterator = actual.iterator(); // 获取扫描器的迭代器
    assertThat(iterator.hasNext()).isTrue(); // 验证迭代器有下一个元素
    assertThat(iterator.next()).isEqualTo(result1); // 验证迭代器的下一个元素是result1
    assertThat(iterator.hasNext()).isTrue(); // 验证迭代器有下一个元素
    assertThat(iterator.next()).isEqualTo(result2); // 验证迭代器的下一个元素是result2
    assertThat(iterator.hasNext()).isTrue(); // 验证迭代器有下一个元素
    assertThat(iterator.next()).isEqualTo(result3); // 验证迭代器的下一个元素是result3
    assertThat(iterator.hasNext()).isFalse(); // 验证迭代器没有下一个元素
    actual.close(); // 关闭扫描器

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证begin()方法被调用
    verify(transaction).commit(); // 验证transaction.commit()方法被调用
    verify(scanner).close(); // 验证scanner.close()方法被调用
  }

  @Test // 标记为测试方法
  public void // 测试方法：验证当事务的getScanner()方法抛出CrudException异常时，getScanner()方法抛出CrudException异常并回滚事务
      getScanner_CrudExceptionThrownByTransactionGetScanner_ShouldRollbackTransactionAndThrowCrudException()
          throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象

    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用
    doReturn(transaction) // 设置模拟行为：调用begin()方法时返回模拟的事务对象
        .when(spied) // 对spy对象进行设置
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 设置begin()方法的参数匹配条件

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder() // 使用构建器创建Scan操作
            .namespace("ns") // 指定命名空间
            .table("tbl") // 指定表名
            .partitionKey(Key.ofText("p1", "val")) // 指定分区键
            .build(); // 构建Scan对象

    when(transaction.getScanner(scan)).thenThrow(CrudException.class); // 设置模拟行为：调用transaction.getScanner()方法时抛出CrudException异常

    // Act Assert // 执行和断言阶段：验证方法调用时抛出预期的异常
    assertThatThrownBy(() -> spied.getScanner(scan)).isInstanceOf(CrudException.class); // 验证调用getScanner()方法时抛出CrudException异常

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证begin()方法被调用
    verify(transaction).rollback(); // 验证transaction.rollback()方法被调用（异常时回滚事务）
  }

  @Test // 标记为测试方法
  public void // 测试方法：验证当扫描器的one()方法抛出CrudException异常时，getScanner()方法抛出CrudException异常并回滚事务
      getScannerAndScannerOne_CrudExceptionThrownByScannerOne_ShouldRollbackTransactionAndThrowCrudException()
          throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象

    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用
    doReturn(transaction) // 设置模拟行为：调用begin()方法时返回模拟的事务对象
        .when(spied) // 对spy对象进行设置
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 设置begin()方法的参数匹配条件

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder() // 使用构建器创建Scan操作
            .namespace("ns") // 指定命名空间
            .table("tbl") // 指定表名
            .partitionKey(Key.ofText("p1", "val")) // 指定分区键
            .build(); // 构建Scan对象

    TransactionCrudOperable.Scanner scanner = mock(TransactionCrudOperable.Scanner.class); // 创建事务CRUD操作扫描器的模拟对象
    when(transaction.getScanner(scan)).thenReturn(scanner); // 设置模拟行为：调用transaction.getScanner()方法时返回模拟的扫描器

    when(scanner.one()).thenThrow(CrudException.class); // 设置模拟行为：调用scanner.one()方法时抛出CrudException异常

    // Act Assert // 执行和断言阶段：验证方法调用时抛出预期的异常
    TransactionManagerCrudOperable.Scanner actual = spied.getScanner(scan); // 调用getScanner()方法获取扫描器
    assertThatThrownBy(actual::one).isInstanceOf(CrudException.class); // 验证调用扫描器的one()方法时抛出CrudException异常

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证begin()方法被调用
    verify(scanner).close(); // 验证scanner.close()方法被调用
    verify(transaction).rollback(); // 验证transaction.rollback()方法被调用（异常时回滚事务）
  }

  @Test // 标记为测试方法
  public void // 测试方法：验证当扫描器的all()方法抛出CrudException异常时，getScanner()方法抛出CrudException异常并回滚事务
      getScannerAndScannerAll_CrudExceptionThrownByScannerAll_ShouldRollbackTransactionAndThrowCrudException()
          throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象
    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用
    doReturn(transaction) // 设置模拟行为：调用begin()方法时返回模拟的事务对象
        .when(spied) // 对spy对象进行设置
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 设置begin()方法的参数匹配条件

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder() // 使用构建器创建Scan操作
            .namespace("ns") // 指定命名空间
            .table("tbl") // 指定表名
            .partitionKey(Key.ofText("p1", "val")) // 指定分区键
            .build(); // 构建Scan对象

    TransactionCrudOperable.Scanner scanner = mock(TransactionCrudOperable.Scanner.class); // 创建事务CRUD操作扫描器的模拟对象
    when(transaction.getScanner(scan)).thenReturn(scanner); // 设置模拟行为：调用transaction.getScanner()方法时返回模拟的扫描器

    when(scanner.all()).thenThrow(CrudException.class); // 设置模拟行为：调用scanner.all()方法时抛出CrudException异常

    // Act Assert // 执行和断言阶段：验证方法调用时抛出预期的异常
    TransactionManagerCrudOperable.Scanner actual = spied.getScanner(scan); // 调用getScanner()方法获取扫描器
    assertThatThrownBy(actual::all).isInstanceOf(CrudException.class); // 验证调用扫描器的all()方法时抛出CrudException异常

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证begin()方法被调用
    verify(scanner).close(); // 验证scanner.close()方法被调用
    verify(transaction).rollback(); // 验证transaction.rollback()方法被调用（异常时回滚事务）
  }

  @Test // 标记为测试方法
  public void // 测试方法：验证当扫描器的close()方法抛出CrudException异常时，getScanner()方法抛出CrudException异常并回滚事务
      getScannerAndScannerClose_CrudExceptionThrownByScannerClose_ShouldRollbackTransactionAndThrowCrudException()
          throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象
    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用
    doReturn(transaction) // 设置模拟行为：调用begin()方法时返回模拟的事务对象
        .when(spied) // 对spy对象进行设置
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 设置begin()方法的参数匹配条件

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder() // 使用构建器创建Scan操作
            .namespace("ns") // 指定命名空间
            .table("tbl") // 指定表名
            .partitionKey(Key.ofText("p1", "val")) // 指定分区键
            .build(); // 构建Scan对象

    TransactionCrudOperable.Scanner scanner = mock(TransactionCrudOperable.Scanner.class); // 创建事务CRUD操作扫描器的模拟对象
    when(transaction.getScanner(scan)).thenReturn(scanner); // 设置模拟行为：调用transaction.getScanner()方法时返回模拟的扫描器

    doThrow(CrudException.class).when(scanner).close(); // 设置模拟行为：调用scanner.close()方法时抛出CrudException异常

    // Act Assert // 执行和断言阶段：验证方法调用时抛出预期的异常
    TransactionManagerCrudOperable.Scanner actual = spied.getScanner(scan); // 调用getScanner()方法获取扫描器
    assertThatThrownBy(actual::close).isInstanceOf(CrudException.class); // 验证调用扫描器的close()方法时抛出CrudException异常

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证begin()方法被调用
    verify(scanner).close(); // 验证scanner.close()方法被调用
    verify(transaction).rollback(); // 验证transaction.rollback()方法被调用（异常时回滚事务）
  }

  @Test // 标记为测试方法
  public void // 测试方法：验证当事务的commit()方法抛出CommitConflictException异常时，扫描器的close()方法抛出CrudConflictException异常并回滚事务
      getScannerAndScannerClose_CommitConflictExceptionThrownByTransactionCommit_ShouldRollbackTransactionAndThrowCrudConflictException()
          throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象

    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用
    doReturn(transaction) // 设置模拟行为：调用begin()方法时返回模拟的事务对象
        .when(spied) // 对spy对象进行设置
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 设置begin()方法的参数匹配条件
    doThrow(CommitConflictException.class).when(transaction).commit(); // 设置模拟行为：调用transaction.commit()方法时抛出CommitConflictException异常

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder() // 使用构建器创建Scan操作
            .namespace("ns") // 指定命名空间
            .table("tbl") // 指定表名
            .partitionKey(Key.ofText("p1", "val")) // 指定分区键
            .build(); // 构建Scan对象

    TransactionCrudOperable.Scanner scanner = mock(TransactionCrudOperable.Scanner.class); // 创建事务CRUD操作扫描器的模拟对象
    when(transaction.getScanner(scan)).thenReturn(scanner); // 设置模拟行为：调用transaction.getScanner()方法时返回模拟的扫描器

    // Act Assert // 执行和断言阶段：验证方法调用时抛出预期的异常
    TransactionManagerCrudOperable.Scanner actual = spied.getScanner(scan); // 调用getScanner()方法获取扫描器
    assertThatThrownBy(actual::close).isInstanceOf(CrudConflictException.class); // 验证调用扫描器的close()方法时抛出CrudConflictException异常

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证begin()方法被调用
    verify(scanner).close(); // 验证scanner.close()方法被调用
    verify(transaction).rollback(); // 验证transaction.rollback()方法被调用（异常时回滚事务）
  }

  @Test // 标记为测试方法
  public void // 测试方法：验证当事务的commit()方法抛出UnknownTransactionStatusException异常时，扫描器的close()方法抛出UnknownTransactionStatusException异常
      getScannerAndScannerClose_UnknownTransactionStatusExceptionByTransactionCommit_ShouldThrowUnknownTransactionStatusException()
          throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象

    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用
    doReturn(transaction) // 设置模拟行为：调用begin()方法时返回模拟的事务对象
        .when(spied) // 对spy对象进行设置
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 设置begin()方法的参数匹配条件
    doThrow(UnknownTransactionStatusException.class).when(transaction).commit(); // 设置模拟行为：调用transaction.commit()方法时抛出UnknownTransactionStatusException异常

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder() // 使用构建器创建Scan操作
            .namespace("ns") // 指定命名空间
            .table("tbl") // 指定表名
            .partitionKey(Key.ofText("p1", "val")) // 指定分区键
            .build(); // 构建Scan对象

    TransactionCrudOperable.Scanner scanner = mock(TransactionCrudOperable.Scanner.class); // 创建事务CRUD操作扫描器的模拟对象
    when(transaction.getScanner(scan)).thenReturn(scanner); // 设置模拟行为：调用transaction.getScanner()方法时返回模拟的扫描器

    // Act Assert // 执行和断言阶段：验证方法调用时抛出预期的异常
    TransactionManagerCrudOperable.Scanner actual = spied.getScanner(scan); // 调用getScanner()方法获取扫描器
    assertThatThrownBy(actual::close).isInstanceOf(UnknownTransactionStatusException.class); // 验证调用扫描器的close()方法时抛出UnknownTransactionStatusException异常

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证begin()方法被调用
    verify(scanner).close(); // 验证scanner.close()方法被调用
  }

  @Test // 标记为测试方法
  public void // 测试方法：验证当事务的commit()方法抛出CommitException异常时，扫描器的close()方法抛出CrudException异常并回滚事务
      getScannerAndScannerClose_CommitExceptionThrownByTransactionCommit_ShouldRollbackTransactionAndThrowCrudException()
          throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象

    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用
    doReturn(transaction) // 设置模拟行为：调用begin()方法时返回模拟的事务对象
        .when(spied) // 对spy对象进行设置
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 设置begin()方法的参数匹配条件
    doThrow(CommitException.class).when(transaction).commit(); // 设置模拟行为：调用transaction.commit()方法时抛出CommitException异常

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder() // 使用构建器创建Scan操作
            .namespace("ns") // 指定命名空间
            .table("tbl") // 指定表名
            .partitionKey(Key.ofText("p1", "val")) // 指定分区键
            .build(); // 构建Scan对象

    TransactionCrudOperable.Scanner scanner = mock(TransactionCrudOperable.Scanner.class); // 创建事务CRUD操作扫描器的模拟对象
    when(transaction.getScanner(scan)).thenReturn(scanner); // 设置模拟行为：调用transaction.getScanner()方法时返回模拟的扫描器

    // Act Assert // 执行和断言阶段：验证方法调用时抛出预期的异常
    TransactionManagerCrudOperable.Scanner actual = spied.getScanner(scan); // 调用getScanner()方法获取扫描器
    assertThatThrownBy(actual::close).isInstanceOf(CrudException.class); // 验证调用扫描器的close()方法时抛出CrudException异常

    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证begin()方法被调用
    verify(scanner).close(); // 验证scanner.close()方法被调用
    verify(transaction).rollback(); // 验证transaction.rollback()方法被调用（异常时回滚事务）
  }

  @Test // 标记为测试方法
  public void put_ShouldPut() throws TransactionException { // 测试方法：验证put()方法能够成功执行放置操作
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象

    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用
    doReturn(transaction) // 设置模拟行为：调用begin()方法时返回模拟的事务对象
        .when(spied) // 对spy对象进行设置
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 设置begin()方法的参数匹配条件，非只读、单次CRUD操作

    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器创建Put操作
            .namespace("ns") // 指定命名空间
            .table("tbl") // 指定表名
            .partitionKey(Key.ofInt("pk", 0)) // 指定分区键
            .intValue("col", 0) // 指定整数值列
            .build(); // 构建Put对象

    // Act // 执行阶段：调用被测试的方法
    spied.put(put); // 调用put()方法执行放置操作

    // Assert // 断言阶段：验证执行结果是否符合预期
    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 验证begin()方法被调用，参数为任意字符串、快照隔离、非只读、单次CRUD操作
    verify(transaction).put(put); // 验证transaction.put()方法被调用
    verify(transaction).commit(); // 验证transaction.commit()方法被调用
  }

  @Test // 标记为测试方法
  public void put_MultiplePutsGiven_ShouldPut() throws TransactionException { // 测试方法：验证put()方法能够成功执行多个放置操作
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象

    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用
    doReturn(transaction) // 设置模拟行为：调用begin()方法时返回模拟的事务对象
        .when(spied) // 对spy对象进行设置
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 设置begin()方法的参数匹配条件，非只读、单次CRUD操作

    List<Put> puts = // 创建Put操作列表
        Arrays.asList( // 使用Arrays.asList创建列表
            Put.newBuilder() // 第一个Put操作
                .namespace("ns") // 指定命名空间
                .table("tbl") // 指定表名
                .partitionKey(Key.ofInt("pk", 0)) // 指定分区键
                .intValue("col", 0) // 指定整数值列
                .build(), // 构建Put对象
            Put.newBuilder() // 第二个Put操作
                .namespace("ns") // 指定命名空间
                .table("tbl") // 指定表名
                .partitionKey(Key.ofInt("pk", 1)) // 指定分区键
                .intValue("col", 1) // 指定整数值列
                .build(), // 构建Put对象
            Put.newBuilder() // 第三个Put操作
                .namespace("ns") // 指定命名空间
                .table("tbl") // 指定表名
                .partitionKey(Key.ofInt("pk", 2)) // 指定分区键
                .intValue("col", 2) // 指定整数值列
                .build()); // 构建Put对象

    // Act // 执行阶段：调用被测试的方法
    spied.put(puts); // 调用put()方法执行多个放置操作

    // Assert // 断言阶段：验证执行结果是否符合预期
    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 验证begin()方法被调用，参数为任意字符串、快照隔离、非只读、单次CRUD操作
    verify(transaction).put(puts); // 验证transaction.put()方法被调用
    verify(transaction).commit(); // 验证transaction.commit()方法被调用
  }

  @Test // 标记为测试方法
  public void insert_ShouldInsert() throws TransactionException { // 测试方法：验证insert()方法能够成功执行插入操作
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象

    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用
    doReturn(transaction) // 设置模拟行为：调用begin()方法时返回模拟的事务对象
        .when(spied) // 对spy对象进行设置
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 设置begin()方法的参数匹配条件，非只读、单次CRUD操作

    Insert insert = // 创建Insert操作对象
        Insert.newBuilder() // 使用构建器创建Insert操作
            .namespace("ns") // 指定命名空间
            .table("tbl") // 指定表名
            .partitionKey(Key.ofInt("pk", 0)) // 指定分区键
            .intValue("col", 0) // 指定整数值列
            .build(); // 构建Insert对象

    // Act // 执行阶段：调用被测试的方法
    spied.insert(insert); // 调用insert()方法执行插入操作

    // Assert // 断言阶段：验证执行结果是否符合预期
    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 验证begin()方法被调用，参数为任意字符串、快照隔离、非只读、单次CRUD操作
    verify(transaction).insert(insert); // 验证transaction.insert()方法被调用
    verify(transaction).commit(); // 验证transaction.commit()方法被调用
  }

  @Test // 标记为测试方法
  public void upsert_ShouldUpsert() throws TransactionException { // 测试方法：验证upsert()方法能够成功执行插入或更新操作
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象

    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用
    doReturn(transaction) // 设置模拟行为：调用begin()方法时返回模拟的事务对象
        .when(spied) // 对spy对象进行设置
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 设置begin()方法的参数匹配条件，非只读、单次CRUD操作

    Upsert upsert = // 创建Upsert操作对象
        Upsert.newBuilder() // 使用构建器创建Upsert操作
            .namespace("ns") // 指定命名空间
            .table("tbl") // 指定表名
            .partitionKey(Key.ofInt("pk", 0)) // 指定分区键
            .intValue("col", 0) // 指定整数值列
            .build(); // 构建Upsert对象

    // Act // 执行阶段：调用被测试的方法
    spied.upsert(upsert); // 调用upsert()方法执行插入或更新操作

    // Assert // 断言阶段：验证执行结果是否符合预期
    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 验证begin()方法被调用，参数为任意字符串、快照隔离、非只读、单次CRUD操作
    verify(transaction).upsert(upsert); // 验证transaction.upsert()方法被调用
    verify(transaction).commit(); // 验证transaction.commit()方法被调用
  }

  @Test // 标记为测试方法
  public void update_ShouldUpdate() throws TransactionException { // 测试方法：验证update()方法能够成功执行更新操作
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象

    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用
    doReturn(transaction) // 设置模拟行为：调用begin()方法时返回模拟的事务对象
        .when(spied) // 对spy对象进行设置
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 设置begin()方法的参数匹配条件，非只读、单次CRUD操作

    Update update = // 创建Update操作对象
        Update.newBuilder() // 使用构建器创建Update操作
            .namespace("ns") // 指定命名空间
            .table("tbl") // 指定表名
            .partitionKey(Key.ofInt("pk", 0)) // 指定分区键
            .intValue("col", 0) // 指定整数值列
            .build(); // 构建Update对象

    // Act // 执行阶段：调用被测试的方法
    spied.update(update); // 调用update()方法执行更新操作

    // Assert // 断言阶段：验证执行结果是否符合预期
    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 验证begin()方法被调用，参数为任意字符串、快照隔离、非只读、单次CRUD操作
    verify(transaction).update(update); // 验证transaction.update()方法被调用
    verify(transaction).commit(); // 验证transaction.commit()方法被调用
  }

  @Test // 标记为测试方法
  public void delete_ShouldDelete() throws TransactionException { // 测试方法：验证delete()方法能够成功执行删除操作
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象

    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用
    doReturn(transaction) // 设置模拟行为：调用begin()方法时返回模拟的事务对象
        .when(spied) // 对spy对象进行设置
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 设置begin()方法的参数匹配条件，非只读、单次CRUD操作

    Delete delete = // 创建Delete操作对象
        Delete.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("pk", 0)).build(); // 使用构建器创建Delete操作，指定命名空间、表名和分区键

    // Act // 执行阶段：调用被测试的方法
    spied.delete(delete); // 调用delete()方法执行删除操作

    // Assert // 断言阶段：验证执行结果是否符合预期
    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 验证begin()方法被调用，参数为任意字符串、快照隔离、非只读、单次CRUD操作
    verify(transaction).delete(delete); // 验证transaction.delete()方法被调用
    verify(transaction).commit(); // 验证transaction.commit()方法被调用
  }

  @Test // 标记为测试方法
  public void delete_MultipleDeletesGiven_ShouldDelete() throws TransactionException { // 测试方法：验证delete()方法能够成功执行多个删除操作
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象

    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用
    doReturn(transaction) // 设置模拟行为：调用begin()方法时返回模拟的事务对象
        .when(spied) // 对spy对象进行设置
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 设置begin()方法的参数匹配条件，非只读、单次CRUD操作

    List<Delete> deletes = // 创建Delete操作列表
        Arrays.asList( // 使用Arrays.asList创建列表
            Delete.newBuilder() // 第一个Delete操作
                .namespace("ns") // 指定命名空间
                .table("tbl") // 指定表名
                .partitionKey(Key.ofInt("pk", 0)) // 指定分区键
                .build(), // 构建Delete对象
            Delete.newBuilder() // 第二个Delete操作
                .namespace("ns") // 指定命名空间
                .table("tbl") // 指定表名
                .partitionKey(Key.ofInt("pk", 1)) // 指定分区键
                .build(), // 构建Delete对象
            Delete.newBuilder() // 第三个Delete操作
                .namespace("ns") // 指定命名空间
                .table("tbl") // 指定表名
                .partitionKey(Key.ofInt("pk", 2)) // 指定分区键
                .build()); // 构建Delete对象

    // Act // 执行阶段：调用被测试的方法
    spied.delete(deletes); // 调用delete()方法执行多个删除操作

    // Assert // 断言阶段：验证执行结果是否符合预期
    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 验证begin()方法被调用，参数为任意字符串、快照隔离、非只读、单次CRUD操作
    verify(transaction).delete(deletes); // 验证transaction.delete()方法被调用
    verify(transaction).commit(); // 验证transaction.commit()方法被调用
  }

  @Test // 标记为测试方法
  public void mutate_ShouldMutate() throws TransactionException { // 测试方法：验证mutate()方法能够成功执行多个变更操作
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象

    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用
    doReturn(transaction) // 设置模拟行为：调用begin()方法时返回模拟的事务对象
        .when(spied) // 对spy对象进行设置
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 设置begin()方法的参数匹配条件，非只读、单次CRUD操作

    List<Mutation> mutations = // 创建变更操作列表
        Arrays.asList( // 使用Arrays.asList创建列表
            Put.newBuilder() // Put操作
                .namespace("ns") // 指定命名空间
                .table("tbl") // 指定表名
                .partitionKey(Key.ofInt("pk", 0)) // 指定分区键
                .intValue("col", 0) // 指定整数值列
                .build(), // 构建Put对象
            Insert.newBuilder() // Insert操作
                .namespace("ns") // 指定命名空间
                .table("tbl") // 指定表名
                .partitionKey(Key.ofInt("pk", 1)) // 指定分区键
                .intValue("col", 1) // 指定整数值列
                .build(), // 构建Insert对象
            Upsert.newBuilder() // Upsert操作
                .namespace("ns") // 指定命名空间
                .table("tbl") // 指定表名
                .partitionKey(Key.ofInt("pk", 2)) // 指定分区键
                .intValue("col", 2) // 指定整数值列
                .build(), // 构建Upsert对象
            Update.newBuilder() // Update操作
                .namespace("ns") // 指定命名空间
                .table("tbl") // 指定表名
                .partitionKey(Key.ofInt("pk", 3)) // 指定分区键
                .intValue("col", 3) // 指定整数值列
                .build(), // 构建Update对象
            Delete.newBuilder() // Delete操作
                .namespace("ns") // 指定命名空间
                .table("tbl") // 指定表名
                .partitionKey(Key.ofInt("pk", 4)) // 指定分区键
                .build()); // 构建Delete对象

    // Act // 执行阶段：调用被测试的方法
    spied.mutate(mutations); // 调用mutate()方法执行多个变更操作

    // Assert // 断言阶段：验证执行结果是否符合预期
    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(false), eq(true)); // 验证begin()方法被调用，参数为任意字符串、快照隔离、非只读、单次CRUD操作
    verify(transaction).mutate(mutations); // 验证transaction.mutate()方法被调用
    verify(transaction).commit(); // 验证transaction.commit()方法被调用
  }

  @Test // 标记为测试方法
  public void batch_ShouldBatch() throws TransactionException { // 测试方法：验证batch()方法能够成功执行批量操作
    // Arrange // 准备阶段：设置测试所需的数据和对象
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象

    ConsensusCommitManager spied = spy(manager); // 创建管理器的spy对象，用于验证方法调用
    doReturn(transaction) // 设置模拟行为：调用begin()方法时返回模拟的事务对象
        .when(spied) // 对spy对象进行设置
        .begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 设置begin()方法的参数匹配条件，只读、单次CRUD操作

    @SuppressWarnings("unchecked") // 抑制未检查类型转换的警告
    List<Operation> operations = mock(List.class); // 创建操作列表的模拟对象

    @SuppressWarnings("unchecked") // 抑制未检查类型转换的警告
    List<CrudOperable.BatchResult> batchResults = mock(List.class); // 创建批量结果列表的模拟对象

    when(transaction.batch(operations)).thenReturn(batchResults); // 设置模拟行为：调用transaction.batch()方法时返回批量结果

    // Act // 执行阶段：调用被测试的方法
    List<CrudOperable.BatchResult> actual = spied.batch(operations); // 调用batch()方法执行批量操作

    // Assert // 断言阶段：验证执行结果是否符合预期
    verify(spied).begin(anyString(), eq(Isolation.SNAPSHOT), eq(true), eq(true)); // 验证begin()方法被调用，参数为任意字符串、快照隔离、只读、单次CRUD操作
    verify(transaction).batch(operations); // 验证transaction.batch()方法被调用
    verify(transaction).commit(); // 验证transaction.commit()方法被调用
    assertThat(actual).isEqualTo(batchResults); // 验证返回的批量结果与预期结果相同
  }
}