package com.scalar.db.common; // 包声明，定义测试类所属的包路径

import static org.assertj.core.api.Assertions.assertThat; // 静态导入断言工具类，用于验证测试结果
import static org.assertj.core.api.Assertions.assertThatCode; // 静态导入断言工具类，用于验证代码执行不抛出异常
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 静态导入断言工具类，用于验证代码执行抛出指定异常
import static org.mockito.ArgumentMatchers.anyString; // 静态导入Mockito参数匹配器，用于匹配任意字符串参数
import static org.mockito.Mockito.doThrow; // 静态导入Mockito方法，用于设置模拟对象抛出异常
import static org.mockito.Mockito.mock; // 静态导入Mockito方法，用于创建模拟对象
import static org.mockito.Mockito.only; // 静态导入Mockito验证方法，用于验证方法仅被调用一次
import static org.mockito.Mockito.verify; // 静态导入Mockito验证方法，用于验证方法调用情况
import static org.mockito.Mockito.when; // 静态导入Mockito方法，用于设置模拟对象的行为

import com.scalar.db.api.Delete; // 导入删除操作API接口
import com.scalar.db.api.Get; // 导入获取操作API接口
import com.scalar.db.api.Insert; // 导入插入操作API接口
import com.scalar.db.api.Mutation; // 导入变更操作API接口
import com.scalar.db.api.Operation; // 导入操作API接口
import com.scalar.db.api.Put; // 导入放置操作API接口
import com.scalar.db.api.Scan; // 导入扫描操作API接口
import com.scalar.db.api.TwoPhaseCommitTransaction; // 导入两阶段提交事务API接口
import com.scalar.db.api.TwoPhaseCommitTransactionManager; // 导入两阶段提交事务管理器API接口
import com.scalar.db.api.Update; // 导入更新操作API接口
import com.scalar.db.api.Upsert; // 导入插入或更新操作API接口
import com.scalar.db.exception.transaction.AbortException; // 导入事务中止异常类
import com.scalar.db.exception.transaction.CommitException; // 导入事务提交异常类
import com.scalar.db.exception.transaction.PreparationException; // 导入事务准备异常类
import com.scalar.db.exception.transaction.RollbackException; // 导入事务回滚异常类
import com.scalar.db.exception.transaction.TransactionException; // 导入事务异常基类
import com.scalar.db.exception.transaction.UnknownTransactionStatusException; // 导入未知事务状态异常类
import com.scalar.db.exception.transaction.ValidationException; // 导入事务验证异常类
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // 导入FindBugs注解，用于抑制静态分析警告
import java.util.List; // 导入Java集合框架的List接口
import org.junit.jupiter.api.BeforeEach; // 导入JUnit 5的BeforeEach注解，用于在每个测试方法执行前执行初始化
import org.junit.jupiter.api.Nested; // 导入JUnit 5的Nested注解，用于创建嵌套的测试类
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，用于标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于创建模拟对象
import org.mockito.MockitoAnnotations; // 导入Mockito工具类，用于初始化Mock对象

public class StateManagedTwoPhaseCommitTransactionManagerTest { // 测试类，用于测试状态管理的两阶段提交事务管理器，验证其状态转换和操作约束

  @Mock private TwoPhaseCommitTransactionManager wrappedTransactionManager; // 使用Mock注解创建被包装的两阶段提交事务管理器的模拟对象，用于测试状态管理器的事务管理功能

  private StateManagedTwoPhaseCommitTransactionManager transactionManager; // 声明待测试的状态管理两阶段提交事务管理器实例，用于验证其状态管理逻辑

  @BeforeEach // 在每个测试方法执行前运行，用于初始化测试环境
  public void setUp() throws Exception { // 测试初始化方法，抛出Exception以处理可能的初始化异常
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解，自动初始化所有@Mock注解的字段，close()用于释放资源

    // Arrange // 准备阶段注释，标记测试数据的准备
    transactionManager = // 创建状态管理两阶段提交事务管理器实例
        new StateManagedTwoPhaseCommitTransactionManager(wrappedTransactionManager); // 使用被包装的事务管理器初始化状态管理器，使其能够跟踪和管理事务状态
  }

  @Test // 标记为测试方法，验证begin方法的行为
  public void begin_ShouldReturnStateManagedTransaction() throws TransactionException { // 测试begin方法应该返回状态管理的事务对象，声明可能抛出事务异常
    // Arrange // 准备阶段，设置模拟对象的行为
    when(wrappedTransactionManager.begin()).thenReturn(mock(TwoPhaseCommitTransaction.class)); // 设置被包装事务管理器的begin方法返回模拟的两阶段提交事务对象
    when(wrappedTransactionManager.begin(anyString())) // 设置被包装事务管理器的带事务ID的begin方法
        .thenReturn(mock(TwoPhaseCommitTransaction.class)); // 返回模拟的两阶段提交事务对象

    // Act // 执行阶段，调用被测试的方法
    TwoPhaseCommitTransaction transaction1 = transactionManager.begin(); // 调用无参begin方法，获取第一个事务对象
    TwoPhaseCommitTransaction transaction2 = transactionManager.begin("txId"); // 调用带事务ID的begin方法，获取第二个事务对象

    // Assert // 断言阶段，验证测试结果
    assertThat(transaction1) // 验证第一个事务对象
        .isInstanceOf(StateManagedTwoPhaseCommitTransactionManager.StateManagedTransaction.class); // 断言是状态管理事务类的实例
    assertThat(transaction2) // 验证第二个事务对象
        .isInstanceOf(StateManagedTwoPhaseCommitTransactionManager.StateManagedTransaction.class); // 断言是状态管理事务类的实例
  }

  @Test // 标记为测试方法，验证start方法的行为
  public void start_ShouldReturnStateManagedTransaction() throws TransactionException { // 测试start方法应该返回状态管理的事务对象，声明可能抛出事务异常
    // Arrange // 准备阶段，设置模拟对象的行为
    when(wrappedTransactionManager.start()).thenReturn(mock(TwoPhaseCommitTransaction.class)); // 设置被包装事务管理器的start方法返回模拟的两阶段提交事务对象
    when(wrappedTransactionManager.start(anyString())) // 设置被包装事务管理器的带事务ID的start方法
        .thenReturn(mock(TwoPhaseCommitTransaction.class)); // 返回模拟的两阶段提交事务对象

    // Act // 执行阶段，调用被测试的方法
    TwoPhaseCommitTransaction transaction1 = transactionManager.start(); // 调用无参start方法，获取第一个事务对象
    TwoPhaseCommitTransaction transaction2 = transactionManager.start("txId"); // 调用带事务ID的start方法，获取第二个事务对象

    // Assert // 断言阶段，验证测试结果
    assertThat(transaction1) // 验证第一个事务对象
        .isInstanceOf(StateManagedTwoPhaseCommitTransactionManager.StateManagedTransaction.class); // 断言是状态管理事务类的实例
    assertThat(transaction2) // 验证第二个事务对象
        .isInstanceOf(StateManagedTwoPhaseCommitTransactionManager.StateManagedTransaction.class); // 断言是状态管理事务类的实例
  }

  @SuppressFBWarnings({"SIC_INNER_SHOULD_BE_STATIC", "EI_EXPOSE_REP2"}) // 抑制FindBugs警告：内部类应该是静态的、暴露内部表示
  @SuppressWarnings("ClassCanBeStatic") // 抑制编译器警告：类可以是静态的
  @Nested // 创建嵌套测试类，用于组织相关的测试方法
  public class StateManagedTransactionTest { // 嵌套测试类，专门用于测试状态管理事务的行为和状态转换

    @Mock private TwoPhaseCommitTransaction wrappedTransaction; // 使用Mock注解创建被包装的两阶段提交事务的模拟对象，用于测试状态管理事务的代理行为

    private StateManagedTwoPhaseCommitTransactionManager.StateManagedTransaction transaction; // 声明待测试的状态管理事务实例，用于验证其状态管理和操作约束

    @BeforeEach // 在每个嵌套测试方法执行前运行，用于初始化测试环境
    public void setUp() throws Exception { // 测试初始化方法，抛出Exception以处理可能的初始化异常
      MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解，自动初始化所有@Mock注解的字段，close()用于释放资源

      // Arrange // 准备阶段注释，标记测试数据的准备
      transaction = // 创建状态管理事务实例
          new StateManagedTwoPhaseCommitTransactionManager.StateManagedTransaction( // 通过状态管理事务管理器的内部类构造函数创建
              wrappedTransaction); // 使用被包装的事务对象初始化状态管理事务，使其能够跟踪和管理事务状态
    }

    @Test // 标记为测试方法，验证CRUD操作在正常状态下的行为
    public void crud_ShouldNotThrowAnyException() { // 测试所有CRUD操作在初始状态下不应该抛出任何异常
      // Arrange // 准备阶段，创建各种操作的模拟对象
      Get get = mock(Get.class); // 创建获取操作的模拟对象
      Scan scan = mock(Scan.class); // 创建扫描操作的模拟对象
      Put put = mock(Put.class); // 创建放置操作的模拟对象
      @SuppressWarnings("unchecked") // 抑制未检查类型转换的编译器警告
      List<Put> puts = (List<Put>) mock(List.class); // 创建放置操作列表的模拟对象
      Delete delete = mock(Delete.class); // 创建删除操作的模拟对象
      @SuppressWarnings("unchecked") // 抑制未检查类型转换的编译器警告
      List<Delete> deletes = (List<Delete>) mock(List.class); // 创建删除操作列表的模拟对象
      Insert insert = mock(Insert.class); // 创建插入操作的模拟对象
      Upsert upsert = mock(Upsert.class); // 创建插入或更新操作的模拟对象
      Update update = mock(Update.class); // 创建更新操作的模拟对象
      @SuppressWarnings("unchecked") // 抑制未检查类型转换的编译器警告
      List<Mutation> mutations = (List<Mutation>) mock(List.class); // 创建变更操作列表的模拟对象
      @SuppressWarnings("unchecked") // 抑制未检查类型转换的编译器警告
      List<Operation> operations = (List<Operation>) mock(List.class); // 创建操作列表的模拟对象

      // Act Assert // 执行并断言阶段，验证所有CRUD操作都不会抛出异常
      assertThatCode(() -> transaction.get(get)).doesNotThrowAnyException(); // 验证get操作不抛出异常
      assertThatCode(() -> transaction.scan(scan)).doesNotThrowAnyException(); // 验证scan操作不抛出异常
      assertThatCode(() -> transaction.getScanner(scan)).doesNotThrowAnyException(); // 验证getScanner操作不抛出异常
      assertThatCode(() -> transaction.put(put)).doesNotThrowAnyException(); // 验证put操作不抛出异常
      assertThatCode(() -> transaction.put(puts)).doesNotThrowAnyException(); // 验证批量put操作不抛出异常
      assertThatCode(() -> transaction.delete(delete)).doesNotThrowAnyException(); // 验证delete操作不抛出异常
      assertThatCode(() -> transaction.delete(deletes)).doesNotThrowAnyException(); // 验证批量delete操作不抛出异常
      assertThatCode(() -> transaction.insert(insert)).doesNotThrowAnyException(); // 验证insert操作不抛出异常
      assertThatCode(() -> transaction.upsert(upsert)).doesNotThrowAnyException(); // 验证upsert操作不抛出异常
      assertThatCode(() -> transaction.update(update)).doesNotThrowAnyException(); // 验证update操作不抛出异常
      assertThatCode(() -> transaction.mutate(mutations)).doesNotThrowAnyException(); // 验证mutate操作不抛出异常
      assertThatCode(() -> transaction.batch(operations)).doesNotThrowAnyException(); // 验证batch操作不抛出异常
    }

    @Test // 标记为测试方法，验证CRUD操作在prepare之后的行为
    public void crud_AfterPrepare_ShouldThrowIllegalStateException() throws PreparationException { // 测试在调用prepare后执行CRUD操作应该抛出非法状态异常，声明可能抛出准备异常
      // Arrange // 准备阶段，创建各种操作的模拟对象并调用prepare
      Get get = mock(Get.class); // 创建获取操作的模拟对象
      Scan scan = mock(Scan.class); // 创建扫描操作的模拟对象
      Put put = mock(Put.class); // 创建放置操作的模拟对象
      @SuppressWarnings("unchecked") // 抑制未检查类型转换的编译器警告
      List<Put> puts = (List<Put>) mock(List.class); // 创建放置操作列表的模拟对象
      Delete delete = mock(Delete.class); // 创建删除操作的模拟对象
      @SuppressWarnings("unchecked") // 抑制未检查类型转换的编译器警告
      List<Delete> deletes = (List<Delete>) mock(List.class); // 创建删除操作列表的模拟对象
      Insert insert = mock(Insert.class); // 创建插入操作的模拟对象
      Upsert upsert = mock(Upsert.class); // 创建插入或更新操作的模拟对象
      Update update = mock(Update.class); // 创建更新操作的模拟对象
      @SuppressWarnings("unchecked") // 抑制未检查类型转换的编译器警告
      List<Mutation> mutations = (List<Mutation>) mock(List.class); // 创建变更操作列表的模拟对象
      @SuppressWarnings("unchecked") // 抑制未检查类型转换的编译器警告
      List<Operation> operations = (List<Operation>) mock(List.class); // 创建操作列表的模拟对象

      transaction.prepare(); // 调用prepare方法，将事务状态转换为PREPARED状态

      // Act Assert // 执行并断言阶段，验证所有CRUD操作都抛出非法状态异常
      assertThatThrownBy(() -> transaction.get(get)).isInstanceOf(IllegalStateException.class); // 验证get操作抛出非法状态异常
      assertThatThrownBy(() -> transaction.scan(scan)).isInstanceOf(IllegalStateException.class); // 验证scan操作抛出非法状态异常
      assertThatThrownBy(() -> transaction.getScanner(scan)) // 验证getScanner操作
          .isInstanceOf(IllegalStateException.class); // 抛出非法状态异常
      assertThatThrownBy(() -> transaction.put(put)).isInstanceOf(IllegalStateException.class); // 验证put操作抛出非法状态异常
      assertThatThrownBy(() -> transaction.put(puts)).isInstanceOf(IllegalStateException.class); // 验证批量put操作抛出非法状态异常
      assertThatThrownBy(() -> transaction.delete(delete)) // 验证delete操作
          .isInstanceOf(IllegalStateException.class); // 抛出非法状态异常
      assertThatThrownBy(() -> transaction.delete(deletes)) // 验证批量delete操作
          .isInstanceOf(IllegalStateException.class); // 抛出非法状态异常
      assertThatThrownBy(() -> transaction.insert(insert)) // 验证insert操作
          .isInstanceOf(IllegalStateException.class); // 抛出非法状态异常
      assertThatThrownBy(() -> transaction.upsert(upsert)) // 验证upsert操作
          .isInstanceOf(IllegalStateException.class); // 抛出非法状态异常
      assertThatThrownBy(() -> transaction.update(update)) // 验证update操作
          .isInstanceOf(IllegalStateException.class); // 抛出非法状态异常
      assertThatThrownBy(() -> transaction.mutate(mutations)) // 验证mutate操作
          .isInstanceOf(IllegalStateException.class); // 抛出非法状态异常
      assertThatThrownBy(() -> transaction.batch(operations)) // 验证batch操作
          .isInstanceOf(IllegalStateException.class); // 抛出非法状态异常
    }

    @Test // 标记为测试方法，验证CRUD操作在rollback之后的行为
    public void crud_AfterRollback_ShouldThrowIllegalStateException() throws RollbackException { // 测试在调用rollback后执行CRUD操作应该抛出非法状态异常，声明可能抛出回滚异常
      // Arrange // 准备阶段，创建各种操作的模拟对象并调用rollback
      Get get = mock(Get.class); // 创建获取操作的模拟对象
      Scan scan = mock(Scan.class); // 创建扫描操作的模拟对象
      Put put = mock(Put.class); // 创建放置操作的模拟对象
      @SuppressWarnings("unchecked") // 抑制未检查类型转换的编译器警告
      List<Put> puts = (List<Put>) mock(List.class); // 创建放置操作列表的模拟对象
      Delete delete = mock(Delete.class); // 创建删除操作的模拟对象
      @SuppressWarnings("unchecked") // 抑制未检查类型转换的编译器警告
      List<Delete> deletes = (List<Delete>) mock(List.class); // 创建删除操作列表的模拟对象
      Insert insert = mock(Insert.class); // 创建插入操作的模拟对象
      Upsert upsert = mock(Upsert.class); // 创建插入或更新操作的模拟对象
      Update update = mock(Update.class); // 创建更新操作的模拟对象
      @SuppressWarnings("unchecked") // 抑制未检查类型转换的编译器警告
      List<Mutation> mutations = (List<Mutation>) mock(List.class); // 创建变更操作列表的模拟对象
      @SuppressWarnings("unchecked") // 抑制未检查类型转换的编译器警告
      List<Operation> operations = (List<Operation>) mock(List.class); // 创建操作列表的模拟对象

      transaction.rollback(); // 调用rollback方法，将事务状态转换为ROLLED_BACK状态

      // Act Assert // 执行并断言阶段，验证所有CRUD操作都抛出非法状态异常
      assertThatThrownBy(() -> transaction.get(get)).isInstanceOf(IllegalStateException.class); // 验证get操作抛出非法状态异常
      assertThatThrownBy(() -> transaction.scan(scan)).isInstanceOf(IllegalStateException.class); // 验证scan操作抛出非法状态异常
      assertThatThrownBy(() -> transaction.getScanner(scan)) // 验证getScanner操作
          .isInstanceOf(IllegalStateException.class); // 抛出非法状态异常
      assertThatThrownBy(() -> transaction.put(put)).isInstanceOf(IllegalStateException.class); // 验证put操作抛出非法状态异常
      assertThatThrownBy(() -> transaction.put(puts)).isInstanceOf(IllegalStateException.class); // 验证批量put操作抛出非法状态异常
      assertThatThrownBy(() -> transaction.delete(delete)) // 验证delete操作
          .isInstanceOf(IllegalStateException.class); // 抛出非法状态异常
      assertThatThrownBy(() -> transaction.delete(deletes)) // 验证批量delete操作
          .isInstanceOf(IllegalStateException.class); // 抛出非法状态异常
      assertThatThrownBy(() -> transaction.insert(insert)) // 验证insert操作
          .isInstanceOf(IllegalStateException.class); // 抛出非法状态异常
      assertThatThrownBy(() -> transaction.upsert(upsert)) // 验证upsert操作
          .isInstanceOf(IllegalStateException.class); // 抛出非法状态异常
      assertThatThrownBy(() -> transaction.update(update)) // 验证update操作
          .isInstanceOf(IllegalStateException.class); // 抛出非法状态异常
      assertThatThrownBy(() -> transaction.mutate(mutations)) // 验证mutate操作
          .isInstanceOf(IllegalStateException.class); // 抛出非法状态异常
      assertThatThrownBy(() -> transaction.batch(operations)) // 验证batch操作
          .isInstanceOf(IllegalStateException.class); // 抛出非法状态异常
    }

    @Test // 标记为测试方法，验证prepare方法在正常状态下的行为
    public void prepare_ShouldNotThrowAnyException() { // 测试prepare方法在初始状态下不应该抛出任何异常
      // Arrange // 准备阶段注释，标记测试数据的准备

      // Act Assert // 执行并断言阶段，验证prepare操作不抛出异常
      assertThatCode(() -> transaction.prepare()).doesNotThrowAnyException(); // 验证prepare方法不抛出异常
    }

    @Test // 标记为测试方法，验证prepare方法重复调用的行为
    public void prepare_Twice_ShouldThrowIllegalStateException() throws PreparationException { // 测试重复调用prepare方法应该抛出非法状态异常，声明可能抛出准备异常
      // Arrange // 准备阶段，调用一次prepare方法
      transaction.prepare(); // 调用prepare方法，将事务状态转换为PREPARED状态

      // Act Assert // 执行并断言阶段，验证第二次调用prepare抛出非法状态异常
      assertThatThrownBy(() -> transaction.prepare()).isInstanceOf(IllegalStateException.class); // 验证重复调用prepare抛出非法状态异常
    }

    @Test // 标记为测试方法，验证validate方法在prepare之后的行为
    public void validate_AfterPrepare_ShouldNotThrowAnyException() throws PreparationException { // 测试在调用prepare后执行validate方法不应该抛出任何异常，声明可能抛出准备异常
      // Arrange // 准备阶段，调用prepare方法
      transaction.prepare(); // 调用prepare方法，将事务状态转换为PREPARED状态

      // Act Assert // 执行并断言阶段，验证validate操作不抛出异常
      assertThatCode(() -> transaction.validate()).doesNotThrowAnyException(); // 验证validate方法不抛出异常
    }

    @Test // 标记为测试方法，验证validate方法重复调用的行为
    public void validate_Twice_ShouldThrowIllegalStateException() // 测试重复调用validate方法应该抛出非法状态异常
        throws PreparationException, ValidationException { // 声明可能抛出准备异常和验证异常
      // Arrange // 准备阶段，调用prepare和validate方法
      transaction.prepare(); // 调用prepare方法，将事务状态转换为PREPARED状态
      transaction.validate(); // 调用validate方法，将事务状态转换为VALIDATED状态

      // Act Assert // 执行并断言阶段，验证第二次调用validate抛出非法状态异常
      assertThatThrownBy(() -> transaction.validate()).isInstanceOf(IllegalStateException.class); // 验证重复调用validate抛出非法状态异常
    }

    @Test // 标记为测试方法，验证validate方法在prepare之前的行为
    public void validate_BeforePrepare_ShouldThrowIllegalStateException() { // 测试在调用prepare之前执行validate方法应该抛出非法状态异常
      // Arrange // 准备阶段注释，标记测试数据的准备

      // Act Assert // 执行并断言阶段，验证在prepare之前调用validate抛出非法状态异常
      assertThatThrownBy(() -> transaction.validate()).isInstanceOf(IllegalStateException.class); // 验证在prepare之前调用validate抛出非法状态异常
    }

    @Test // 标记为测试方法，验证validate方法在prepare失败后的行为
    public void validate_AfterPrepareFailed_ShouldThrowIllegalStateException() // 测试在prepare失败后执行validate方法应该抛出非法状态异常
        throws PreparationException { // 声明可能抛出准备异常
      // Arrange // 准备阶段，设置prepare方法抛出异常并调用prepare
      doThrow(PreparationException.class).when(wrappedTransaction).prepare(); // 设置被包装事务的prepare方法抛出准备异常
      assertThatThrownBy(() -> transaction.prepare()).isInstanceOf(PreparationException.class); // 验证调用prepare抛出准备异常

      // Act Assert // 执行并断言阶段，验证在prepare失败后调用validate抛出非法状态异常
      assertThatThrownBy(() -> transaction.validate()).isInstanceOf(IllegalStateException.class); // 验证在prepare失败后调用validate抛出非法状态异常
    }

    @Test // 标记为测试方法，验证commit方法在prepare之后的行为
    public void commit_AfterPrepare_ShouldNotThrowAnyException() throws PreparationException { // 测试在调用prepare后执行commit方法不应该抛出任何异常，声明可能抛出准备异常
      // Arrange // 准备阶段，调用prepare方法
      transaction.prepare(); // 调用prepare方法，将事务状态转换为PREPARED状态

      // Act Assert // 执行并断言阶段，验证commit操作不抛出异常
      assertThatCode(() -> transaction.commit()).doesNotThrowAnyException(); // 验证commit方法不抛出异常
    }

    @Test // 标记为测试方法，验证commit方法在validate之后的行为
    public void commit_AfterValidate_ShouldNotThrowAnyException() // 测试在调用validate后执行commit方法不应该抛出任何异常
        throws PreparationException, ValidationException { // 声明可能抛出准备异常和验证异常
      // Arrange // 准备阶段，调用prepare和validate方法
      transaction.prepare(); // 调用prepare方法，将事务状态转换为PREPARED状态
      transaction.validate(); // 调用validate方法，将事务状态转换为VALIDATED状态

      // Act Assert // 执行并断言阶段，验证commit操作不抛出异常
      assertThatCode(() -> transaction.commit()).doesNotThrowAnyException(); // 验证commit方法不抛出异常
    }

    @Test // 标记为测试方法，验证commit方法重复调用的行为
    public void commit_Twice_ShouldThrowIllegalStateException() // 测试重复调用commit方法应该抛出非法状态异常
        throws PreparationException, CommitException, UnknownTransactionStatusException { // 声明可能抛出准备异常、提交异常和未知事务状态异常
      // Arrange // 准备阶段，调用prepare和commit方法
      transaction.prepare(); // 调用prepare方法，将事务状态转换为PREPARED状态
      transaction.commit(); // 调用commit方法，将事务状态转换为COMMITTED状态

      // Act Assert // 执行并断言阶段，验证第二次调用commit抛出非法状态异常
      assertThatThrownBy(() -> transaction.commit()).isInstanceOf(IllegalStateException.class); // 验证重复调用commit抛出非法状态异常
    }

    @Test // 标记为测试方法，验证commit方法在prepare失败后的行为
    public void commit_AfterPrepareFailed_ShouldThrowIllegalStateException() // 测试在prepare失败后执行commit方法应该抛出非法状态异常
        throws PreparationException { // 声明可能抛出准备异常
      // Arrange // 准备阶段，设置prepare方法抛出异常并调用prepare
      doThrow(PreparationException.class).when(wrappedTransaction).prepare(); // 设置被包装事务的prepare方法抛出准备异常
      assertThatThrownBy(() -> transaction.prepare()).isInstanceOf(PreparationException.class); // 验证调用prepare抛出准备异常

      // Act Assert // 执行并断言阶段，验证在prepare失败后调用commit抛出非法状态异常
      assertThatThrownBy(() -> transaction.commit()).isInstanceOf(IllegalStateException.class); // 验证在prepare失败后调用commit抛出非法状态异常
    }

    @Test // 标记为测试方法，验证commit方法在validate失败后的行为
    public void commit_AfterValidateFailed_ShouldThrowIllegalStateException() // 测试在validate失败后执行commit方法应该抛出非法状态异常
        throws PreparationException, ValidationException { // 声明可能抛出准备异常和验证异常
      // Arrange // 准备阶段，设置validate方法抛出异常并调用prepare和validate
      doThrow(ValidationException.class).when(wrappedTransaction).validate(); // 设置被包装事务的validate方法抛出验证异常

      transaction.prepare(); // 调用prepare方法，将事务状态转换为PREPARED状态
      assertThatThrownBy(() -> transaction.validate()).isInstanceOf(ValidationException.class); // 验证调用validate抛出验证异常

      // Act Assert // 执行并断言阶段，验证在validate失败后调用commit抛出非法状态异常
      assertThatThrownBy(() -> transaction.commit()).isInstanceOf(IllegalStateException.class); // 验证在validate失败后调用commit抛出非法状态异常
    }

    @Test // 标记为测试方法，验证commit方法在rollback之后的行为
    public void commit_AfterRollback_ShouldThrowIllegalStateException() throws RollbackException { // 测试在调用rollback后执行commit方法应该抛出非法状态异常，声明可能抛出回滚异常
      // Arrange // 准备阶段，调用rollback方法
      transaction.rollback(); // 调用rollback方法，将事务状态转换为ROLLED_BACK状态

      // Act Assert // 执行并断言阶段，验证在rollback之后调用commit抛出非法状态异常
      assertThatThrownBy(() -> transaction.commit()).isInstanceOf(IllegalStateException.class); // 验证在rollback之后调用commit抛出非法状态异常
    }

    @Test // 标记为测试方法，验证rollback方法在正常状态下的行为
    public void rollback_ShouldNotThrowAnyException() { // 测试rollback方法在初始状态下不应该抛出任何异常
      // Arrange // 准备阶段注释，标记测试数据的准备

      // Act Assert // 执行并断言阶段，验证rollback操作不抛出异常
      assertThatCode(() -> transaction.rollback()).doesNotThrowAnyException(); // 验证rollback方法不抛出异常
    }

    @Test // 标记为测试方法，验证rollback方法在commit失败后的行为
    public void rollback_AfterCommitFailed_ShouldNotThrowAnyException() // 测试在commit失败后执行rollback方法不应该抛出任何异常
        throws PreparationException, CommitException, UnknownTransactionStatusException { // 声明可能抛出准备异常、提交异常和未知事务状态异常
      // Arrange // 准备阶段，设置commit方法抛出异常并调用prepare和commit
      doThrow(CommitException.class).when(wrappedTransaction).commit(); // 设置被包装事务的commit方法抛出提交异常

      transaction.prepare(); // 调用prepare方法，将事务状态转换为PREPARED状态
      assertThatThrownBy(() -> transaction.commit()).isInstanceOf(CommitException.class); // 验证调用commit抛出提交异常

      // Act Assert // 执行并断言阶段，验证在commit失败后调用rollback不抛出异常
      assertThatCode(() -> transaction.rollback()).doesNotThrowAnyException(); // 验证在commit失败后调用rollback不抛出异常
    }

    @Test // 标记为测试方法，验证rollback方法在prepare失败后的行为
    public void rollback_AfterPrepareFailed_ShouldNotThrowAnyException() // 测试在prepare失败后执行rollback方法不应该抛出任何异常
        throws PreparationException { // 声明可能抛出准备异常
      // Arrange // 准备阶段，设置prepare方法抛出异常并调用prepare
      doThrow(PreparationException.class).when(wrappedTransaction).prepare(); // 设置被包装事务的prepare方法抛出准备异常
      assertThatThrownBy(() -> transaction.prepare()).isInstanceOf(PreparationException.class); // 验证调用prepare抛出准备异常

      // Act Assert // 执行并断言阶段，验证在prepare失败后调用rollback不抛出异常
      assertThatCode(() -> transaction.rollback()).doesNotThrowAnyException(); // 验证在prepare失败后调用rollback不抛出异常
    }

    @Test // 标记为测试方法，验证rollback方法在validate失败后的行为
    public void rollback_AfterValidateFailed_ShouldNotThrowAnyException() // 测试在validate失败后执行rollback方法不应该抛出任何异常
        throws PreparationException, ValidationException { // 声明可能抛出准备异常和验证异常
      // Arrange // 准备阶段，设置validate方法抛出异常并调用prepare和validate
      doThrow(ValidationException.class).when(wrappedTransaction).validate(); // 设置被包装事务的validate方法抛出验证异常

      transaction.prepare(); // 调用prepare方法，将事务状态转换为PREPARED状态
      assertThatThrownBy(() -> transaction.validate()).isInstanceOf(ValidationException.class); // 验证调用validate抛出验证异常

      // Act Assert // 执行并断言阶段，验证在validate失败后调用rollback不抛出异常
      assertThatCode(() -> transaction.rollback()).doesNotThrowAnyException(); // 验证在validate失败后调用rollback不抛出异常
    }

    @Test // 标记为测试方法，验证rollback方法在commit之后的行为
    public void rollback_AfterCommit_ShouldThrowIllegalStateException() // 测试在commit后执行rollback方法应该抛出非法状态异常
        throws PreparationException, CommitException, UnknownTransactionStatusException { // 声明可能抛出准备异常、提交异常和未知事务状态异常
      // Arrange // 准备阶段，调用prepare和commit方法
      transaction.prepare(); // 调用prepare方法，将事务状态转换为PREPARED状态
      transaction.commit(); // 调用commit方法，将事务状态转换为COMMITTED状态

      // Act Assert // 执行并断言阶段，验证在commit之后调用rollback抛出非法状态异常
      assertThatThrownBy(() -> transaction.rollback()).isInstanceOf(IllegalStateException.class); // 验证在commit之后调用rollback抛出非法状态异常
    }

    @Test // 标记为测试方法，验证rollback方法重复调用的行为
    public void rollback_Twice_ShouldNotThrowAnyExceptionAndCallWrappedTransactionRollbackOnlyOnce() // 测试重复调用rollback方法不应该抛出异常且只调用一次被包装事务的rollback
        throws RollbackException { // 声明可能抛出回滚异常
      // Arrange // 准备阶段，调用一次rollback方法
      transaction.rollback(); // 调用rollback方法，将事务状态转换为ROLLED_BACK状态

      // Act Assert // 执行并断言阶段，验证第二次调用rollback不抛出异常且被包装事务的rollback只被调用一次
      assertThatCode(() -> transaction.rollback()).doesNotThrowAnyException(); // 验证重复调用rollback不抛出异常

      verify(wrappedTransaction, only()).rollback(); // 验证被包装事务的rollback方法仅被调用一次
    }

    @Test // 标记为测试方法，验证abort方法在正常状态下的行为
    public void abort_ShouldNotThrowAnyException() { // 测试abort方法在初始状态下不应该抛出任何异常
      // Arrange // 准备阶段注释，标记测试数据的准备

      // Act Assert // 执行并断言阶段，验证abort操作不抛出异常
      assertThatCode(() -> transaction.abort()).doesNotThrowAnyException(); // 验证abort方法不抛出异常
    }

    @Test // 标记为测试方法，验证abort方法在commit失败后的行为
    public void abort_AfterCommitFailed_ShouldNotThrowAnyException() // 测试在commit失败后执行abort方法不应该抛出任何异常
        throws PreparationException, CommitException, UnknownTransactionStatusException { // 声明可能抛出准备异常、提交异常和未知事务状态异常
      // Arrange // 准备阶段，设置commit方法抛出异常并调用prepare和commit
      doThrow(CommitException.class).when(wrappedTransaction).commit(); // 设置被包装事务的commit方法抛出提交异常

      transaction.prepare(); // 调用prepare方法，将事务状态转换为PREPARED状态
      assertThatThrownBy(() -> transaction.commit()).isInstanceOf(CommitException.class); // 验证调用commit抛出提交异常

      // Act Assert // 执行并断言阶段，验证在commit失败后调用abort不抛出异常
      assertThatCode(() -> transaction.abort()).doesNotThrowAnyException(); // 验证在commit失败后调用abort不抛出异常
    }

    @Test // 标记为测试方法，验证abort方法在prepare失败后的行为
    public void abort_AfterPrepareFailed_ShouldNotThrowAnyException() throws PreparationException { // 测试在prepare失败后执行abort方法不应该抛出任何异常，声明可能抛出准备异常
      // Arrange // 准备阶段，设置prepare方法抛出异常并调用prepare
      doThrow(PreparationException.class).when(wrappedTransaction).prepare(); // 设置被包装事务的prepare方法抛出准备异常
      assertThatThrownBy(() -> transaction.prepare()).isInstanceOf(PreparationException.class); // 验证调用prepare抛出准备异常

      // Act Assert // 执行并断言阶段，验证在prepare失败后调用abort不抛出异常
      assertThatCode(() -> transaction.abort()).doesNotThrowAnyException(); // 验证在prepare失败后调用abort不抛出异常
    }

    @Test // 标记为测试方法，验证abort方法在validate失败后的行为
    public void abort_AfterValidateFailed_ShouldNotThrowAnyException() // 测试在validate失败后执行abort方法不应该抛出任何异常
        throws PreparationException, ValidationException { // 声明可能抛出准备异常和验证异常
      // Arrange // 准备阶段，设置validate方法抛出异常并调用prepare和validate
      doThrow(ValidationException.class).when(wrappedTransaction).validate(); // 设置被包装事务的validate方法抛出验证异常

      transaction.prepare(); // 调用prepare方法，将事务状态转换为PREPARED状态
      assertThatThrownBy(() -> transaction.validate()).isInstanceOf(ValidationException.class); // 验证调用validate抛出验证异常

      // Act Assert // 执行并断言阶段，验证在validate失败后调用abort不抛出异常
      assertThatCode(() -> transaction.abort()).doesNotThrowAnyException(); // 验证在validate失败后调用abort不抛出异常
    }

    @Test // 标记为测试方法，验证abort方法在commit之后的行为
    public void abort_AfterCommit_ShouldThrowIllegalStateException() // 测试在commit后执行abort方法应该抛出非法状态异常
        throws PreparationException, CommitException, UnknownTransactionStatusException { // 声明可能抛出准备异常、提交异常和未知事务状态异常
      // Arrange // 准备阶段，调用prepare和commit方法
      transaction.prepare(); // 调用prepare方法，将事务状态转换为PREPARED状态
      transaction.commit(); // 调用commit方法，将事务状态转换为COMMITTED状态

      // Act Assert // 执行并断言阶段，验证在commit之后调用abort抛出非法状态异常
      assertThatThrownBy(() -> transaction.abort()).isInstanceOf(IllegalStateException.class); // 验证在commit之后调用abort抛出非法状态异常
    }

    @Test // 标记为测试方法，验证abort方法重复调用的行为
    public void abort_Twice_ShouldNotThrowAnyExceptionAndCallWrappedTransactionAbortOnlyOnce() // 测试重复调用abort方法不应该抛出异常且只调用一次被包装事务的abort
        throws AbortException { // 声明可能抛出中止异常
      // Arrange // 准备阶段，调用一次abort方法
      transaction.abort(); // 调用abort方法，将事务状态转换为ABORTED状态

      // Act Assert // 执行并断言阶段，验证第二次调用abort不抛出异常且被包装事务的abort只被调用一次
      assertThatCode(() -> transaction.abort()).doesNotThrowAnyException(); // 验证重复调用abort不抛出异常

      verify(wrappedTransaction, only()).abort(); // 验证被包装事务的abort方法仅被调用一次
    }
  }
}