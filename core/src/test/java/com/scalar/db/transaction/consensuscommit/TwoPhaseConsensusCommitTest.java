package com.scalar.db.transaction.consensuscommit; // 两阶段共识提交事务测试类包声明，用于测试TwoPhaseConsensusCommit类的各种行为

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于断言测试结果
import static org.assertj.core.api.Assertions.assertThatCode; // 导入AssertJ的代码执行断言，用于验证代码是否抛出异常
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ的异常断言，用于验证是否抛出特定异常
import static org.mockito.ArgumentMatchers.any; // 导入Mockito的任意参数匹配器，用于模拟方法调用时的参数匹配
import static org.mockito.Mockito.doNothing; // 导入Mockito的doNothing方法，用于模拟void方法不执行任何操作
import static org.mockito.Mockito.doThrow; // 导入Mockito的doThrow方法，用于模拟方法抛出异常
import static org.mockito.Mockito.mock; // 导入Mockito的mock方法，用于创建模拟对象
import static org.mockito.Mockito.never; // 导入Mockito的never验证模式，用于验证方法从未被调用
import static org.mockito.Mockito.spy; // 导入Mockito的spy方法，用于创建部分模拟对象（可以监视真实对象的行为）
import static org.mockito.Mockito.times; // 导入Mockito的times验证模式，用于验证方法被调用的次数
import static org.mockito.Mockito.verify; // 导入Mockito的verify方法，用于验证模拟对象的方法是否被调用
import static org.mockito.Mockito.when; // 导入Mockito的when方法，用于设置模拟对象的行为

import com.scalar.db.api.ConditionBuilder; // 导入条件构建器，用于构建条件表达式
import com.scalar.db.api.CrudOperable; // 导入CRUD操作接口，定义基本的增删改查操作
import com.scalar.db.api.Delete; // 导入删除操作类
import com.scalar.db.api.Get; // 导入获取操作类
import com.scalar.db.api.Insert; // 导入插入操作类
import com.scalar.db.api.Put; // 导入放置操作类
import com.scalar.db.api.Result; // 导入结果类，表示查询结果
import com.scalar.db.api.Scan; // 导入扫描操作类
import com.scalar.db.api.TransactionCrudOperable; // 导入事务CRUD操作接口，定义事务中的增删改查操作
import com.scalar.db.api.TransactionState; // 导入事务状态枚举，表示事务的各种状态（如已提交、已中止等）
import com.scalar.db.api.Update; // 导入更新操作类
import com.scalar.db.api.Upsert; // 导入插入或更新操作类
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常，表示存储操作执行时发生的异常
import com.scalar.db.exception.transaction.CommitConflictException; // 导入提交冲突异常，表示事务提交时发生冲突
import com.scalar.db.exception.transaction.CommitException; // 导入提交异常，表示事务提交时发生的异常
import com.scalar.db.exception.transaction.CrudConflictException; // 导入CRUD冲突异常，表示CRUD操作时发生冲突
import com.scalar.db.exception.transaction.CrudException; // 导入CRUD异常，表示CRUD操作时发生的异常
import com.scalar.db.exception.transaction.PreparationConflictException; // 导入准备阶段冲突异常，表示事务准备阶段发生冲突
import com.scalar.db.exception.transaction.PreparationException; // 导入准备阶段异常，表示事务准备阶段发生的异常
import com.scalar.db.exception.transaction.RollbackException; // 导入回滚异常，表示事务回滚时发生的异常
import com.scalar.db.exception.transaction.TransactionException; // 导入事务异常基类，表示所有事务异常的父类
import com.scalar.db.exception.transaction.UnknownTransactionStatusException; // 导入未知事务状态异常，表示无法确定事务状态
import com.scalar.db.exception.transaction.UnsatisfiedConditionException; // 导入条件不满足异常，表示操作条件未满足
import com.scalar.db.exception.transaction.ValidationException; // 导入验证异常，表示事务验证阶段发生的异常
import com.scalar.db.io.Key; // 导入键类，用于表示数据库记录的键
import java.util.Arrays; // 导入Java数组工具类
import java.util.Collections; // 导入Java集合工具类
import java.util.List; // 导入Java列表接口
import java.util.Optional; // 导入Java可选类，用于可能为空的值
import org.junit.jupiter.api.BeforeEach; // 导入JUnit 5的BeforeEach注解，用于在每个测试方法执行前执行初始化
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，用于标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于自动创建模拟对象
import org.mockito.MockitoAnnotations; // 导入Mockito注解处理器，用于初始化Mock注解

public class TwoPhaseConsensusCommitTest { // 测试类：两阶段共识提交事务的单元测试类，测试TwoPhaseConsensusCommit类的各种操作和行为

  private static final String ANY_NAMESPACE = "namespace"; // 定义测试用的命名空间常量
  private static final String ANY_TABLE_NAME = "table"; // 定义测试用的表名常量
  private static final String ANY_NAME_1 = "name1"; // 定义测试用的列名1常量
  private static final String ANY_NAME_2 = "name2"; // 定义测试用的列名2常量
  private static final String ANY_NAME_3 = "name3"; // 定义测试用的列名3常量
  private static final String ANY_TEXT_1 = "text1"; // 定义测试用的文本值1常量
  private static final String ANY_TEXT_2 = "text2"; // 定义测试用的文本值2常量
  private static final String ANY_TEXT_3 = "text3"; // 定义测试用的文本值3常量
  private static final String ANY_TEXT_4 = "text4"; // 定义测试用的文本值4常量
  private static final String ANY_TX_ID = "any_id"; // 定义测试用的事务ID常量

  private TransactionContext context; // 事务上下文对象，包含事务的元数据和状态信息
  @Mock private Snapshot snapshot; // 模拟的快照对象，用于事务的快照隔离
  @Mock private CrudHandler crud; // 模拟的CRUD处理器，用于处理事务中的增删改查操作
  @Mock private CommitHandler commit; // 模拟的提交处理器，用于处理事务的提交逻辑
  @Mock private ConsensusCommitOperationChecker operationChecker; // 模拟的操作检查器，用于验证操作的有效性

  private TwoPhaseConsensusCommit transaction; // 被测试的两阶段共识提交事务对象

  @BeforeEach // 在每个测试方法执行前运行，用于初始化测试环境
  public void setUp() throws Exception { // 测试设置方法，初始化模拟对象和被测试的事务对象
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解，创建所有@Mock标注的模拟对象

    // Arrange // 准备阶段：创建测试所需的对象和配置
    context = spy(new TransactionContext(ANY_TX_ID, snapshot, Isolation.SNAPSHOT, false, false)); // 创建并监视事务上下文对象，使用快照隔离级别
    transaction = new TwoPhaseConsensusCommit(context, crud, commit, operationChecker); // 创建被测试的两阶段共识提交事务对象
  }

  private Get prepareGet() { // 辅助方法：准备一个Get操作对象用于测试
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用文本类型
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚簇键，使用文本类型
    return Get.newBuilder() // 使用构建器模式创建Get对象
        .namespace(ANY_NAMESPACE) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚簇键
        .build(); // 构建Get对象并返回
  }

  private Scan prepareScan() { // 辅助方法：准备一个Scan操作对象用于测试
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用文本类型
    return Scan.newBuilder() // 使用构建器模式创建Scan对象
        .namespace(ANY_NAMESPACE) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .build(); // 构建Scan对象并返回
  }

  private Put preparePut() { // 辅助方法：准备一个Put操作对象用于测试
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用文本类型
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚簇键，使用文本类型
    return Put.newBuilder() // 使用构建器模式创建Put对象
        .namespace(ANY_NAMESPACE) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚簇键
        .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
        .build(); // 构建Put对象并返回
  }

  private Delete prepareDelete() { // 辅助方法：准备一个Delete操作对象用于测试
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用文本类型
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚簇键，使用文本类型
    return Delete.newBuilder() // 使用构建器模式创建Delete对象
        .namespace(ANY_NAMESPACE) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚簇键
        .build(); // 构建Delete对象并返回
  }

  @Test // 标记为测试方法
  public void get_GetGiven_ShouldCallCrudHandlerGet() throws CrudException, ExecutionException { // 测试方法：验证get操作会调用CrudHandler的get方法
    // Arrange // 准备阶段：设置测试数据和模拟对象的行为
    Get get = prepareGet(); // 准备Get操作对象
    doNothing().when(operationChecker).check(get, context); // 设置操作检查器在检查时不抛出异常
    TransactionResult result = mock(TransactionResult.class); // 创建模拟的事务结果对象
    when(crud.get(get, context)).thenReturn(Optional.of(result)); // 设置CRUD处理器在执行get时返回模拟的结果

    // Act // 执行阶段：调用被测试的方法
    Optional<Result> actual = transaction.get(get); // 执行事务的get操作

    // Assert // 断言阶段：验证执行结果
    assertThat(actual).isPresent(); // 验证返回的结果存在
    verify(operationChecker).check(get, context); // 验证操作检查器的check方法被调用
    verify(crud).get(get, context); // 验证CRUD处理器的get方法被调用
  }

  @Test // 标记为测试方法
  public void get_OperationCheckerThrowsExecutionException_ShouldThrowCrudException() // 测试方法：验证当操作检查器抛出执行异常时，get操作会抛出CRUD异常
      throws ExecutionException, CrudException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：设置测试数据和模拟对象的行为
    Get get = prepareGet(); // 准备Get操作对象
    ExecutionException exception = new ExecutionException("operation check failed"); // 创建执行异常对象
    doThrow(exception).when(operationChecker).check(get, context); // 设置操作检查器在检查时抛出执行异常

    // Act Assert // 执行和断言阶段：验证是否抛出正确的异常
    assertThatThrownBy(() -> transaction.get(get)) // 验证调用get方法时会抛出异常
        .isInstanceOf(CrudException.class) // 验证抛出的异常类型是CrudException
        .hasMessage("operation check failed. Transaction ID: " + ANY_TX_ID) // 验证异常消息包含特定文本
        .hasCause(exception); // 验证异常的原因是原始的执行异常
    verify(operationChecker).check(get, context); // 验证操作检查器的check方法被调用
    verify(crud, never()).get(any(), any()); // 验证CRUD处理器的get方法从未被调用
  }

  @Test // 标记为测试方法
  public void scan_ScanGiven_ShouldCallCrudHandlerScan() throws CrudException, ExecutionException { // 测试方法：验证scan操作会调用CrudHandler的scan方法
    // Arrange // 准备阶段：设置测试数据和模拟对象的行为
    Scan scan = prepareScan(); // 准备Scan操作对象
    doNothing().when(operationChecker).check(scan, context); // 设置操作检查器在检查时不抛出异常
    TransactionResult result = mock(TransactionResult.class); // 创建模拟的事务结果对象
    List<Result> results = Collections.singletonList(result); // 创建包含单个结果的列表
    when(crud.scan(scan, context)).thenReturn(results); // 设置CRUD处理器在执行scan时返回结果列表

    // Act // 执行阶段：调用被测试的方法
    List<Result> actual = transaction.scan(scan); // 执行事务的scan操作

    // Assert // 断言阶段：验证执行结果
    assertThat(actual.size()).isEqualTo(1); // 验证返回的结果列表大小为1
    verify(operationChecker).check(scan, context); // 验证操作检查器的check方法被调用
    verify(crud).scan(scan, context); // 验证CRUD处理器的scan方法被调用
  }

  @Test // 标记为测试方法
  public void scan_OperationCheckerThrowsExecutionException_ShouldThrowCrudException() // 测试方法：验证当操作检查器抛出执行异常时，scan操作会抛出CRUD异常
      throws ExecutionException, CrudException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：设置测试数据和模拟对象的行为
    Scan scan = prepareScan(); // 准备Scan操作对象
    ExecutionException exception = new ExecutionException("operation check failed"); // 创建执行异常对象
    doThrow(exception).when(operationChecker).check(scan, context); // 设置操作检查器在检查时抛出执行异常

    // Act Assert // 执行和断言阶段：验证是否抛出正确的异常
    assertThatThrownBy(() -> transaction.scan(scan)) // 验证调用scan方法时会抛出异常
        .isInstanceOf(CrudException.class) // 验证抛出的异常类型是CrudException
        .hasMessage("operation check failed. Transaction ID: " + ANY_TX_ID) // 验证异常消息包含特定文本
        .hasCause(exception); // 验证异常的原因是原始的执行异常
    verify(operationChecker).check(scan, context); // 验证操作检查器的check方法被调用
    verify(crud, never()).scan(any(), any()); // 验证CRUD处理器的scan方法从未被调用
  }

  @Test // 标记为测试方法
  public void getScannerAndScannerOne_ShouldCallCrudHandlerGetScannerAndScannerOne() // 测试方法：验证getScanner和scanner.one()操作会调用CrudHandler的相应方法
      throws CrudException, ExecutionException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：设置测试数据和模拟对象的行为
    Scan scan = prepareScan(); // 准备Scan操作对象
    doNothing().when(operationChecker).check(scan, context); // 设置操作检查器在检查时不抛出异常
    TransactionCrudOperable.Scanner scanner = mock(TransactionCrudOperable.Scanner.class); // 创建模拟的扫描器对象
    Result result = mock(Result.class); // 创建模拟的结果对象
    when(scanner.one()).thenReturn(Optional.of(result)); // 设置扫描器的one方法返回包含结果的可选对象
    when(crud.getScanner(scan, context)).thenReturn(scanner); // 设置CRUD处理器在执行getScanner时返回模拟的扫描器

    // Act // 执行阶段：调用被测试的方法
    TransactionCrudOperable.Scanner actualScanner = transaction.getScanner(scan); // 执行事务的getScanner操作
    Optional<Result> actualResult = actualScanner.one(); // 调用扫描器的one方法获取单个结果

    // Assert // 断言阶段：验证执行结果
    assertThat(actualResult).hasValue(result); // 验证返回的结果包含预期的值
    verify(operationChecker).check(scan, context); // 验证操作检查器的check方法被调用
    verify(crud).getScanner(scan, context); // 验证CRUD处理器的getScanner方法被调用
    verify(scanner).one(); // 验证扫描器的one方法被调用
  }

  @Test // 标记为测试方法
  public void getScannerAndScannerAll_ShouldCallCrudHandlerGetScannerAndScannerAll() // 测试方法：验证getScanner和scanner.all()操作会调用CrudHandler的相应方法
      throws CrudException, ExecutionException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：设置测试数据和模拟对象的行为
    Scan scan = prepareScan(); // 准备Scan操作对象
    doNothing().when(operationChecker).check(scan, context); // 设置操作检查器在检查时不抛出异常
    TransactionCrudOperable.Scanner scanner = mock(TransactionCrudOperable.Scanner.class); // 创建模拟的扫描器对象
    Result result1 = mock(Result.class); // 创建第一个模拟的结果对象
    Result result2 = mock(Result.class); // 创建第二个模拟的结果对象
    when(scanner.all()).thenReturn(Arrays.asList(result1, result2)); // 设置扫描器的all方法返回两个结果的列表
    when(crud.getScanner(scan, context)).thenReturn(scanner); // 设置CRUD处理器在执行getScanner时返回模拟的扫描器

    // Act // 执行阶段：调用被测试的方法
    TransactionCrudOperable.Scanner actualScanner = transaction.getScanner(scan); // 执行事务的getScanner操作
    List<Result> actualResults = actualScanner.all(); // 调用扫描器的all方法获取所有结果

    // Assert // 断言阶段：验证执行结果
    assertThat(actualResults).containsExactly(result1, result2); // 验证返回的结果列表包含预期的两个结果
    verify(operationChecker).check(scan, context); // 验证操作检查器的check方法被调用
    verify(crud).getScanner(scan, context); // 验证CRUD处理器的getScanner方法被调用
    verify(scanner).all(); // 验证扫描器的all方法被调用
  }

  @Test // 标记为测试方法
  public void getScanner_OperationCheckerThrowsExecutionException_ShouldThrowCrudException() // 测试方法：验证当操作检查器抛出执行异常时，getScanner操作会抛出CRUD异常
      throws ExecutionException, CrudException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：设置测试数据和模拟对象的行为
    Scan scan = prepareScan(); // 准备Scan操作对象
    ExecutionException exception = new ExecutionException("operation check failed"); // 创建执行异常对象
    doThrow(exception).when(operationChecker).check(scan, context); // 设置操作检查器在检查时抛出执行异常

    // Act Assert // 执行和断言阶段：验证是否抛出正确的异常
    assertThatThrownBy(() -> transaction.getScanner(scan)) // 验证调用getScanner方法时会抛出异常
        .isInstanceOf(CrudException.class) // 验证抛出的异常类型是CrudException
        .hasMessage("operation check failed. Transaction ID: " + ANY_TX_ID) // 验证异常消息包含特定文本
        .hasCause(exception); // 验证异常的原因是原始的执行异常
    verify(operationChecker).check(scan, context); // 验证操作检查器的check方法被调用
    verify(crud, never()).getScanner(any(), any()); // 验证CRUD处理器的getScanner方法从未被调用
  }

  @Test // 标记为测试方法
  public void put_PutGiven_ShouldCallCrudHandlerPut() throws ExecutionException, CrudException { // 测试方法：验证put操作会调用CrudHandler的put方法
    // Arrange // 准备阶段：设置测试数据
    Put put = preparePut(); // 准备Put操作对象

    // Act // 执行阶段：调用被测试的方法
    transaction.put(put); // 执行事务的put操作

    // Assert // 断言阶段：验证执行结果
    verify(crud).put(put, context); // 验证CRUD处理器的put方法被调用
    verify(operationChecker).check(put); // 验证操作检查器的check方法被调用
  }

  @Test // 标记为测试方法
  public void put_TwoPutsGiven_ShouldCallCrudHandlerPutTwice() // 测试方法：验证执行两次put操作会调用CrudHandler的put方法两次
      throws ExecutionException, CrudException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：设置测试数据
    Put put = preparePut(); // 准备Put操作对象

    // Act // 执行阶段：调用被测试的方法
    transaction.put(Arrays.asList(put, put)); // 执行两次put操作

    // Assert // 断言阶段：验证执行结果
    verify(crud, times(2)).put(put, context); // 验证CRUD处理器的put方法被调用两次
    verify(operationChecker, times(2)).check(put); // 验证操作检查器的check方法被调用两次
  }

  @Test // 标记为测试方法
  public void delete_DeleteGiven_ShouldCallCrudHandlerDelete() // 测试方法：验证delete操作会调用CrudHandler的delete方法
      throws CrudException, ExecutionException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：设置测试数据
    Delete delete = prepareDelete(); // 准备Delete操作对象

    // Act // 执行阶段：调用被测试的方法
    transaction.delete(delete); // 执行事务的delete操作

    // Assert // 断言阶段：验证执行结果
    verify(crud).delete(delete, context); // 验证CRUD处理器的delete方法被调用
    verify(operationChecker).check(delete); // 验证操作检查器的check方法被调用
  }

  @Test // 标记为测试方法
  public void delete_TwoDeletesGiven_ShouldCallCrudHandlerDeleteTwice() // 测试方法：验证执行两次delete操作会调用CrudHandler的delete方法两次
      throws CrudException, ExecutionException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：设置测试数据
    Delete delete = prepareDelete(); // 准备Delete操作对象

    // Act // 执行阶段：调用被测试的方法
    transaction.delete(Arrays.asList(delete, delete)); // 执行两次delete操作

    // Assert // 断言阶段：验证执行结果
    verify(crud, times(2)).delete(delete, context); // 验证CRUD处理器的delete方法被调用两次
    verify(operationChecker, times(2)).check(delete); // 验证操作检查器的check方法被调用两次
  }

  @Test // 标记为测试方法
  public void insert_InsertGiven_ShouldCallCrudHandlerPut() // 测试方法：验证insert操作会转换为Put操作并调用CrudHandler的put方法
      throws CrudException, ExecutionException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：设置测试数据
    Insert insert = // 准备Insert操作对象
        Insert.newBuilder() // 使用构建器模式创建Insert对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚簇键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Insert对象

    // Act // 执行阶段：调用被测试的方法
    transaction.insert(insert); // 执行事务的insert操作

    // Assert // 断言阶段：验证执行结果
    Put expectedPut = // 创建预期的Put对象
        Put.newBuilder() // 使用构建器模式创建Put对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚簇键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .enableInsertMode() // 启用插入模式（确保只插入不更新）
            .build(); // 构建Put对象
    verify(crud).put(expectedPut, context); // 验证CRUD处理器使用转换后的Put对象调用put方法
    verify(operationChecker).check(expectedPut); // 验证操作检查器检查转换后的Put对象
  }

  @Test // 标记为测试方法
  public void upsert_UpsertGiven_ShouldCallCrudHandlerPut() // 测试方法：验证upsert操作会转换为Put操作并调用CrudHandler的put方法
      throws CrudException, ExecutionException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：设置测试数据
    Upsert upsert = // 准备Upsert操作对象
        Upsert.newBuilder() // 使用构建器模式创建Upsert对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚簇键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Upsert对象

    // Act // 执行阶段：调用被测试的方法
    transaction.upsert(upsert); // 执行事务的upsert操作

    // Assert // 断言阶段：验证执行结果
    Put expectedPut = // 创建预期的Put对象
        Put.newBuilder() // 使用构建器模式创建Put对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚簇键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .enableImplicitPreRead() // 启用隐式预读（用于upsert逻辑）
            .build(); // 构建Put对象
    verify(crud).put(expectedPut, context); // 验证CRUD处理器使用转换后的Put对象调用put方法
    verify(operationChecker).check(expectedPut); // 验证操作检查器检查转换后的Put对象
  }

  @Test // 标记为测试方法
  public void update_UpdateWithoutConditionGiven_ShouldCallCrudHandlerPut() // 测试方法：验证无条件的update操作会转换为Put操作并调用CrudHandler的put方法
      throws CrudException, ExecutionException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：设置测试数据
    Update update = // 准备Update操作对象
        Update.newBuilder() // 使用构建器模式创建Update对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚簇键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Update对象

    // Act // 执行阶段：调用被测试的方法
    transaction.update(update); // 执行事务的update操作

    // Assert // 断言阶段：验证执行结果
    Put expectedPut = // 创建预期的Put对象
        Put.newBuilder() // 使用构建器模式创建Put对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚簇键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .condition(ConditionBuilder.putIfExists()) // 设置条件：仅当记录存在时才更新
            .enableImplicitPreRead() // 启用隐式预读（用于update逻辑）
            .build(); // 构建Put对象
    verify(crud).put(expectedPut, context); // 验证CRUD处理器使用转换后的Put对象调用put方法
    verify(operationChecker).check(expectedPut); // 验证操作检查器检查转换后的Put对象
  }

  @Test // 标记为测试方法
  public void update_UpdateWithConditionGiven_ShouldCallCrudHandlerPut() // 测试方法：验证带条件的update操作会转换为Put操作并调用CrudHandler的put方法
      throws CrudException, ExecutionException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：设置测试数据
    Update update = // 准备Update操作对象
        Update.newBuilder() // 使用构建器模式创建Update对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚簇键
            .textValue(ANY_NAME_3, ANY_TEXT_4) // 设置要更新的列和新值
            .condition( // 设置更新条件
                ConditionBuilder.updateIf( // 使用updateIf条件构建器
                        ConditionBuilder.column(ANY_NAME_3).isEqualToText(ANY_TEXT_3)) // 当列值等于指定文本时
                    .build()) // 构建条件
            .build(); // 构建Update对象

    // Act // 执行阶段：调用被测试的方法
    transaction.update(update); // 执行事务的update操作

    // Assert // 断言阶段：验证执行结果
    Put expectedPut = // 创建预期的Put对象
        Put.newBuilder() // 使用构建器模式创建Put对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚簇键
            .textValue(ANY_NAME_3, ANY_TEXT_4) // 设置要更新的列和新值
            .condition( // 设置Put条件（从Update条件转换而来）
                ConditionBuilder.putIf( // 使用putIf条件构建器
                        ConditionBuilder.column(ANY_NAME_3).isEqualToText(ANY_TEXT_3)) // 当列值等于指定文本时
                    .build()) // 构建条件
            .enableImplicitPreRead() // 启用隐式预读（用于update逻辑）
            .build(); // 构建Put对象
    verify(crud).put(expectedPut, context); // 验证CRUD处理器使用转换后的Put对象调用put方法
    verify(operationChecker).check(expectedPut); // 验证操作检查器检查转换后的Put对象
  }

  @Test // 标记为测试方法
  public void // 测试方法：验证无条件的update操作在CrudHandler抛出UnsatisfiedConditionException时不做任何操作
      update_UpdateWithoutConditionGivenAndUnsatisfiedConditionExceptionThrownByCrudHandler_ShouldDoNothing()
          throws CrudException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：设置测试数据和模拟对象的行为
    Update update = // 准备Update操作对象
        Update.newBuilder() // 使用构建器模式创建Update对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚簇键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Update对象
    Put put = // 创建预期的Put对象
        Put.newBuilder() // 使用构建器模式创建Put对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚簇键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .condition(ConditionBuilder.putIfExists()) // 设置条件：仅当记录存在时才更新
            .enableImplicitPreRead() // 启用隐式预读
            .build(); // 构建Put对象

    doThrow(UnsatisfiedConditionException.class).when(crud).put(put, context); // 设置CRUD处理器在执行put时抛出条件不满足异常

    // Act Assert // 执行和断言阶段：验证不抛出任何异常
    assertThatCode(() -> transaction.update(update)).doesNotThrowAnyException(); // 验证update操作不抛出任何异常
  }

  @Test // 标记为测试方法
  public void // 测试方法：验证带UpdateIf条件的update操作在CrudHandler抛出UnsatisfiedConditionException时抛出UnsatisfiedConditionException
      update_UpdateWithUpdateIfConditionGivenAndUnsatisfiedConditionExceptionThrownByCrudHandler_ShouldThrowUnsatisfiedConditionException()
          throws CrudException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：设置测试数据和模拟对象的行为
    Update update = // 准备Update操作对象
        Update.newBuilder() // 使用构建器模式创建Update对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚簇键
            .textValue(ANY_NAME_3, ANY_TEXT_4) // 设置要更新的列和新值
            .condition( // 设置更新条件
                ConditionBuilder.updateIf( // 使用updateIf条件构建器
                        ConditionBuilder.column(ANY_NAME_3).isEqualToText(ANY_TEXT_3)) // 当列值等于指定文本时
                    .build()) // 构建条件
            .build(); // 构建Update对象
    Put put = // 创建预期的Put对象
        Put.newBuilder() // 使用构建器模式创建Put对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚簇键
            .textValue(ANY_NAME_3, ANY_TEXT_4) // 设置要更新的列和新值
            .condition( // 设置Put条件
                ConditionBuilder.putIf( // 使用putIf条件构建器
                        ConditionBuilder.column(ANY_NAME_3).isEqualToText(ANY_TEXT_3)) // 当列值等于指定文本时
                    .build()) // 构建条件
            .enableImplicitPreRead() // 启用隐式预读
            .build(); // 构建Put对象

    UnsatisfiedConditionException unsatisfiedConditionException = // 创建条件不满足异常对象
        mock(UnsatisfiedConditionException.class); // 创建模拟的条件不满足异常
    when(unsatisfiedConditionException.getMessage()).thenReturn("PutIf"); // 设置异常消息为"PutIf"
    doThrow(unsatisfiedConditionException).when(crud).put(put, context); // 设置CRUD处理器在执行put时抛出条件不满足异常

    // Act Assert // 执行和断言阶段：验证是否抛出正确的异常
    assertThatThrownBy(() -> transaction.update(update)) // 验证调用update方法时会抛出异常
        .isInstanceOf(UnsatisfiedConditionException.class) // 验证抛出的异常类型是UnsatisfiedConditionException
        .hasMessageContaining("UpdateIf") // 验证异常消息包含"UpdateIf"
        .hasMessageNotContaining("PutIf"); // 验证异常消息不包含"PutIf"
  }

  @Test // 标记为测试方法
  public void // 测试方法：验证带UpdateIfExists条件的update操作在CrudHandler抛出UnsatisfiedConditionException时抛出UnsatisfiedConditionException
      update_UpdateWithUpdateIfExistsConditionGivenAndUnsatisfiedConditionExceptionThrownByCrudHandler_ShouldThrowUnsatisfiedConditionException()
          throws CrudException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：设置测试数据和模拟对象的行为
    Update update = // 准备Update操作对象
        Update.newBuilder() // 使用构建器模式创建Update对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚簇键
            .textValue(ANY_NAME_3, ANY_TEXT_4) // 设置要更新的列和新值
            .condition(ConditionBuilder.updateIfExists()) // 设置条件：仅当记录存在时才更新
            .build(); // 构建Update对象
    Put put = // 创建预期的Put对象
        Put.newBuilder() // 使用构建器模式创建Put对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚簇键
            .textValue(ANY_NAME_3, ANY_TEXT_4) // 设置要更新的列和新值
            .condition(ConditionBuilder.putIfExists()) // 设置条件：仅当记录存在时才更新
            .enableImplicitPreRead() // 启用隐式预读
            .build(); // 构建Put对象

    UnsatisfiedConditionException unsatisfiedConditionException = // 创建条件不满足异常对象
        mock(UnsatisfiedConditionException.class); // 创建模拟的条件不满足异常
    when(unsatisfiedConditionException.getMessage()).thenReturn("PutIfExists"); // 设置异常消息为"PutIfExists"
    doThrow(unsatisfiedConditionException).when(crud).put(put, context); // 设置CRUD处理器在执行put时抛出条件不满足异常

    // Act Assert // 执行和断言阶段：验证是否抛出正确的异常
    assertThatThrownBy(() -> transaction.update(update)) // 验证调用update方法时会抛出异常
        .isInstanceOf(UnsatisfiedConditionException.class) // 验证抛出的异常类型是UnsatisfiedConditionException
        .hasMessageContaining("UpdateIfExists") // 验证异常消息包含"UpdateIfExists"
        .hasMessageNotContaining("PutIfExists"); // 验证异常消息不包含"PutIfExists"
  }

  @Test // 标记为测试方法
  public void mutate_MutationsGiven_ShouldCallCrudHandlerPutAndDelete() // 测试方法：验证mutate操作会调用CrudHandler的put和delete方法
      throws CrudException, ExecutionException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：设置测试数据
    Put put = // 准备Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Put对象
    Insert insert = // 准备Insert操作对象
        Insert.newBuilder() // 使用构建器模式创建Insert对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_2)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Insert对象
    Upsert upsert = // 准备Upsert操作对象
        Upsert.newBuilder() // 使用构建器模式创建Upsert对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_3)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Upsert对象
    Update update = // 准备Update操作对象
        Update.newBuilder() // 使用构建器模式创建Update对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_4)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Update对象
    Delete delete = // 准备Delete操作对象
        Delete.newBuilder() // 使用构建器模式创建Delete对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .build(); // 构建Delete对象

    // Act // 执行阶段：调用被测试的方法
    transaction.mutate(Arrays.asList(put, insert, upsert, update, delete)); // 执行事务的mutate操作，包含多种操作类型

    // Assert // 断言阶段：验证执行结果
    Put expectedPutFromInsert = // 创建从Insert转换的预期Put对象
        Put.newBuilder() // 使用构建器模式创建Put对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_2)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .enableInsertMode() // 启用插入模式
            .build(); // 构建Put对象
    Put expectedPutFromUpsert = // 创建从Upsert转换的预期Put对象
        Put.newBuilder() // 使用构建器模式创建Put对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_3)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .enableImplicitPreRead() // 启用隐式预读
            .build(); // 构建Put对象
    Put expectedPutFromUpdate = // 创建从Update转换的预期Put对象
        Put.newBuilder() // 使用构建器模式创建Put对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_4)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .condition(ConditionBuilder.putIfExists()) // 设置条件：仅当记录存在时才更新
            .enableImplicitPreRead() // 启用隐式预读
            .build(); // 构建Put对象

    verify(crud).put(put, context); // 验证CRUD处理器调用put方法处理Put操作
    verify(crud).put(expectedPutFromInsert, context); // 验证CRUD处理器调用put方法处理Insert转换的Put操作
    verify(crud).put(expectedPutFromUpsert, context); // 验证CRUD处理器调用put方法处理Upsert转换的Put操作
    verify(crud).put(expectedPutFromUpdate, context); // 验证CRUD处理器调用put方法处理Update转换的Put操作
    verify(crud).delete(delete, context); // 验证CRUD处理器调用delete方法处理Delete操作
    verify(operationChecker).check(put); // 验证操作检查器检查Put操作
    verify(operationChecker).check(expectedPutFromInsert); // 验证操作检查器检查Insert转换的Put操作
    verify(operationChecker).check(expectedPutFromUpsert); // 验证操作检查器检查Upsert转换的Put操作
    verify(operationChecker).check(expectedPutFromUpdate); // 验证操作检查器检查Update转换的Put操作
    verify(operationChecker).check(delete); // 验证操作检查器检查Delete操作
  }

  @Test // 标记为测试方法
  public void mutate_EmptyMutationsGiven_ShouldThrowIllegalArgumentException() { // 测试方法：验证空的mutate操作会抛出IllegalArgumentException
    // Arrange // 准备阶段：无需特殊准备

    // Act Assert // 执行和断言阶段：验证是否抛出正确的异常
    assertThatThrownBy(() -> transaction.mutate(Collections.emptyList())) // 验证调用mutate方法时会抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型是IllegalArgumentException
  }

  @Test // 标记为测试方法
  public void batch_OperationsGiven_ShouldCallCrudHandlerProperly() // 测试方法：验证batch操作会正确调用CrudHandler的相应方法
      throws CrudException, ExecutionException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：设置测试数据和模拟对象的行为
    Get get = prepareGet(); // 准备Get操作对象
    Scan scan = prepareScan(); // 准备Scan操作对象
    Put put = // 准备Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Put对象
    Insert insert = // 准备Insert操作对象
        Insert.newBuilder() // 使用构建器模式创建Insert对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_2)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Insert对象
    Upsert upsert = // 准备Upsert操作对象
        Upsert.newBuilder() // 使用构建器模式创建Upsert对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_3)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Upsert对象
    Update update = // 准备Update操作对象
        Update.newBuilder() // 使用构建器模式创建Update对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_4)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Update对象
    Delete delete = // 准备Delete操作对象
        Delete.newBuilder() // 使用构建器模式创建Delete对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .build(); // 构建Delete对象

    TransactionResult result1 = mock(TransactionResult.class); // 创建第一个模拟的事务结果对象
    TransactionResult result2 = mock(TransactionResult.class); // 创建第二个模拟的事务结果对象
    TransactionResult result3 = mock(TransactionResult.class); // 创建第三个模拟的事务结果对象

    when(crud.get(get, context)).thenReturn(Optional.of(result1)); // 设置CRUD处理器在执行get时返回第一个结果
    when(crud.scan(scan, context)).thenReturn(Arrays.asList(result2, result3)); // 设置CRUD处理器在执行scan时返回第二和第三个结果

    // Act // 执行阶段：调用被测试的方法
    List<CrudOperable.BatchResult> results = // 执行batch操作并获取结果列表
        transaction.batch(Arrays.asList(get, scan, put, insert, upsert, update, delete)); // 包含多种操作类型的批量操作

    // Assert // 断言阶段：验证执行结果
    Put expectedPutFromInsert = // 创建从Insert转换的预期Put对象
        Put.newBuilder() // 使用构建器模式创建Put对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_2)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .enableInsertMode() // 启用插入模式
            .build(); // 构建Put对象
    Put expectedPutFromUpsert = // 创建从Upsert转换的预期Put对象
        Put.newBuilder() // 使用构建器模式创建Put对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_3)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .enableImplicitPreRead() // 启用隐式预读
            .build(); // 构建Put对象
    Put expectedPutFromUpdate = // 创建从Update转换的预期Put对象
        Put.newBuilder() // 使用构建器模式创建Put对象
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_4)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .condition(ConditionBuilder.putIfExists()) // 设置条件：仅当记录存在时才更新
            .enableImplicitPreRead() // 启用隐式预读
            .build(); // 构建Put对象

    verify(crud).get(get, context); // 验证CRUD处理器调用get方法
    verify(crud).scan(scan, context); // 验证CRUD处理器调用scan方法
    verify(crud).put(put, context); // 验证CRUD处理器调用put方法处理Put操作
    verify(crud).put(expectedPutFromInsert, context); // 验证CRUD处理器调用put方法处理Insert转换的Put操作
    verify(crud).put(expectedPutFromUpsert, context); // 验证CRUD处理器调用put方法处理Upsert转换的Put操作
    verify(crud).put(expectedPutFromUpdate, context); // 验证CRUD处理器调用put方法处理Update转换的Put操作
    verify(crud).delete(delete, context); // 验证CRUD处理器调用delete方法
    verify(operationChecker).check(put); // 验证操作检查器检查Put操作
    verify(operationChecker).check(expectedPutFromInsert); // 验证操作检查器检查Insert转换的Put操作
    verify(operationChecker).check(expectedPutFromUpsert); // 验证操作检查器检查Upsert转换的Put操作
    verify(operationChecker).check(expectedPutFromUpdate); // 验证操作检查器检查Update转换的Put操作
    verify(operationChecker).check(delete); // 验证操作检查器检查Delete操作
    assertThat(results).hasSize(7); // 验证返回的结果列表大小为7
    assertThat(results.get(0).getType()).isEqualTo(CrudOperable.BatchResult.Type.GET); // 验证第一个结果的类型是GET
    assertThat(results.get(0).getGetResult()).hasValue(result1); // 验证第一个结果的Get结果包含result1
    assertThat(results.get(1).getType()).isEqualTo(CrudOperable.BatchResult.Type.SCAN); // 验证第二个结果的类型是SCAN
    assertThat(results.get(1).getScanResult()).containsExactly(result2, result3); // 验证第二个结果的Scan结果包含result2和result3
    assertThat(results.get(2).getType()).isEqualTo(CrudOperable.BatchResult.Type.PUT); // 验证第三个结果的类型是PUT
    assertThat(results.get(3).getType()).isEqualTo(CrudOperable.BatchResult.Type.INSERT); // 验证第四个结果的类型是INSERT
    assertThat(results.get(4).getType()).isEqualTo(CrudOperable.BatchResult.Type.UPSERT); // 验证第五个结果的类型是UPSERT
    assertThat(results.get(5).getType()).isEqualTo(CrudOperable.BatchResult.Type.UPDATE); // 验证第六个结果的类型是UPDATE
    assertThat(results.get(6).getType()).isEqualTo(CrudOperable.BatchResult.Type.DELETE); // 验证第七个结果的类型是DELETE
  }

  @Test // 标记为测试方法
  public void batch_EmptyOperationsGiven_ShouldThrowIllegalArgumentException() { // 测试方法：验证空的batch操作会抛出IllegalArgumentException
    // Arrange // 准备阶段：无需特殊准备

    // Act Assert // 执行和断言阶段：验证是否抛出正确的异常
    assertThatThrownBy(() -> transaction.batch(Collections.emptyList())) // 验证调用batch方法时会抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型是IllegalArgumentException
  }

  @Test // 标记为测试方法
  public void prepare_ProcessedCrudGiven_ShouldPrepareRecordsWithSnapshot() // 测试方法：验证prepare操作会使用快照准备记录
      throws PreparationException, CrudException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：无需特殊准备，依赖默认的mock行为

    // Act // 执行阶段：调用被测试的方法
    transaction.prepare(); // 执行事务的prepare操作

    // Assert // 断言阶段：验证执行结果
    verify(context).areAllScannersClosed(); // 验证检查所有扫描器是否已关闭
    verify(crud).readIfImplicitPreReadEnabled(context); // 验证如果启用了隐式预读则执行读取
    verify(crud).waitForRecoveryCompletionIfNecessary(context); // 验证如果需要则等待恢复完成
    verify(commit).prepareRecords(context); // 验证提交处理器准备记录
  }

  @Test // 标记为测试方法
  public void // 测试方法：验证在隐式预读期间抛出CrudConflictException时，prepare操作会抛出PreparationConflictException
      prepare_ProcessedCrudGiven_CrudConflictExceptionThrownWhileImplicitPreRead_ShouldThrowPreparationConflictException()
          throws CrudException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：设置模拟对象的行为
    doThrow(CrudConflictException.class).when(crud).readIfImplicitPreReadEnabled(context); // 设置CRUD处理器在执行隐式预读时抛出CRUD冲突异常

    // Act Assert // 执行和断言阶段：验证是否抛出正确的异常
    assertThatThrownBy(transaction::prepare).isInstanceOf(PreparationConflictException.class); // 验证调用prepare方法时会抛出PreparationConflictException
  }

  @Test // 标记为测试方法
  public void // 测试方法：验证在隐式预读期间抛出CrudException时，prepare操作会抛出PreparationException
      prepare_ProcessedCrudGiven_CrudExceptionThrownWhileImplicitPreRead_ShouldThrowPreparationException()
          throws CrudException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：设置模拟对象的行为
    doThrow(CrudException.class).when(crud).readIfImplicitPreReadEnabled(context); // 设置CRUD处理器在执行隐式预读时抛出CRUD异常

    // Act Assert // 执行和断言阶段：验证是否抛出正确的异常
    assertThatThrownBy(transaction::prepare).isInstanceOf(PreparationException.class); // 验证调用prepare方法时会抛出PreparationException
  }

  @Test // 标记为测试方法
  public void prepare_ScannerNotClosed_ShouldThrowIllegalStateException() { // 测试方法：验证当扫描器未关闭时，prepare操作会抛出IllegalStateException
    // Arrange // 准备阶段：设置模拟对象的行为
    when(context.areAllScannersClosed()).thenReturn(false); // 设置事务上下文返回扫描器未关闭

    // Act Assert // 执行和断言阶段：验证是否抛出正确的异常
    assertThatThrownBy(() -> transaction.prepare()).isInstanceOf(IllegalStateException.class); // 验证调用prepare方法时会抛出IllegalStateException
  }

  @Test // 标记为测试方法
  public void // 测试方法：验证当CrudHandler的waitForRecoveryCompletionIfNecessary抛出CrudConflictException时，prepare操作会抛出PreparationConflictException
      prepare_CrudConflictExceptionThrownByCrudHandlerWaitForRecoveryCompletionIfNecessary_ShouldThrowPreparationConflictException()
          throws CrudException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：设置模拟对象的行为
    CrudConflictException crudConflictException = mock(CrudConflictException.class); // 创建模拟的CRUD冲突异常
    when(crudConflictException.getMessage()).thenReturn("error"); // 设置异常消息
    doThrow(crudConflictException).when(crud).waitForRecoveryCompletionIfNecessary(context); // 设置CRUD处理器在等待恢复完成时抛出CRUD冲突异常

    // Act Assert // 执行和断言阶段：验证是否抛出正确的异常
    assertThatThrownBy(() -> transaction.prepare()) // 验证调用prepare方法时会抛出异常
        .isInstanceOf(PreparationConflictException.class); // 验证抛出的异常类型是PreparationConflictException
  }

  @Test // 标记为测试方法
  public void // 测试方法：验证当CrudHandler的waitForRecoveryCompletionIfNecessary抛出CrudException时，prepare操作会抛出PreparationException
      prepare_CrudExceptionThrownByCrudHandlerWaitForRecoveryCompletionIfNecessary_ShouldThrowPreparationException()
          throws CrudException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：设置模拟对象的行为
    CrudException crudException = mock(CrudException.class); // 创建模拟的CRUD异常
    when(crudException.getMessage()).thenReturn("error"); // 设置异常消息
    doThrow(crudException).when(crud).waitForRecoveryCompletionIfNecessary(context); // 设置CRUD处理器在等待恢复完成时抛出CRUD异常

    // Act Assert // 执行和断言阶段：验证是否抛出正确的异常
    assertThatThrownBy(transaction::prepare).isInstanceOf(PreparationException.class); // 验证调用prepare方法时会抛出PreparationException
  }

  @Test // 标记为测试方法
  public void validate_ProcessedCrudGiven_ShouldValidateRecordsWithSnapshot() // 测试方法：验证validate操作会使用快照验证记录
      throws ValidationException, PreparationException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：执行prepare操作
    transaction.prepare(); // 执行prepare操作，准备事务

    // Act // 执行阶段：调用被测试的方法
    transaction.validate(); // 执行事务的validate操作

    // Assert // 断言阶段：验证执行结果
    verify(commit).validateRecords(context); // 验证提交处理器验证记录
  }

  @Test // 标记为测试方法
  public void commit_ShouldCommitStateAndRecords() // 测试方法：验证commit操作会提交状态和记录

      throws CommitException, UnknownTransactionStatusException, PreparationException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：执行prepare操作
    transaction.prepare(); // 执行prepare操作，准备事务

    // Act // 执行阶段：调用被测试的方法
    transaction.commit(); // 执行事务的commit操作

    // Assert // 断言阶段：验证执行结果
    verify(commit).commitState(context); // 验证提交处理器提交状态
    verify(commit).commitRecords(context); // 验证提交处理器提交记录
  }

  @Test // 标记为测试方法
  public void commit_SerializableUsedAndValidatedState_ShouldCommitProperly() // 测试方法：验证使用可序列化隔离级别且已验证状态时，commit操作能正确提交
      throws CommitException, UnknownTransactionStatusException, PreparationException,
          ValidationException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：执行prepare和validate操作
    transaction.prepare(); // 执行prepare操作，准备事务
    transaction.validate(); // 执行validate操作，验证事务
    when(context.isValidationRequired()).thenReturn(true); // 设置事务上下文返回需要验证

    // Act // 执行阶段：调用被测试的方法
    transaction.commit(); // 执行事务的commit操作

    // Assert // 断言阶段：验证执行结果
    verify(commit).commitState(context); // 验证提交处理器提交状态
    verify(commit).commitRecords(context); // 验证提交处理器提交记录
  }

  @Test // 标记为测试方法
  public void commit_SerializableUsedAndPreparedState_ShouldThrowIllegalStateException() // 测试方法：验证使用可序列化隔离级别但只执行了prepare操作时，commit操作会抛出IllegalStateException
      throws PreparationException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：只执行prepare操作
    transaction.prepare(); // 执行prepare操作，准备事务
    when(context.isValidationRequired()).thenReturn(true); // 设置事务上下文返回需要验证

    // Act Assert // 执行和断言阶段：验证是否抛出正确的异常
    assertThatThrownBy(transaction::commit).isInstanceOf(IllegalStateException.class); // 验证调用commit方法时会抛出IllegalStateException
  }

  @Test // 标记为测试方法
  public void rollback_ShouldAbortStateAndRollbackRecords() throws TransactionException { // 测试方法：验证rollback操作会中止状态并回滚记录
    // Arrange // 准备阶段：执行prepare操作
    transaction.prepare(); // 执行prepare操作，准备事务

    // Act // 执行阶段：调用被测试的方法
    transaction.rollback(); // 执行事务的rollback操作

    // Assert // 断言阶段：验证执行结果
    verify(context).closeScanners(); // 验证关闭所有扫描器
    verify(commit).abortState(ANY_TX_ID); // 验证提交处理器中止状态
    verify(commit).rollbackRecords(context); // 验证提交处理器回滚记录
  }

  @Test // 标记为测试方法
  public void rollback_CalledAfterPrepareFails_ShouldAbortStateAndRollbackRecords() // 测试方法：验证在prepare失败后调用rollback操作会中止状态并回滚记录
      throws TransactionException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：设置模拟对象的行为
    doThrow(PreparationException.class).when(commit).prepareRecords(context); // 设置提交处理器在准备记录时抛出准备异常

    // Act // 执行阶段：调用prepare操作（预期会失败）和rollback操作
    assertThatThrownBy(transaction::prepare).isInstanceOf(PreparationException.class); // 验证调用prepare方法时会抛出PreparationException
    transaction.rollback(); // 执行rollback操作

    // Assert // 断言阶段：验证执行结果
    verify(context).closeScanners(); // 验证关闭所有扫描器
    verify(commit).abortState(ANY_TX_ID); // 验证提交处理器中止状态
    verify(commit).rollbackRecords(context); // 验证提交处理器回滚记录
  }

  @Test // 标记为测试方法
  public void rollback_CalledAfterCommitFails_ShouldNeverAbortStateAndRollbackRecords() // 测试方法：验证在commit失败后调用rollback操作不会中止状态和回滚记录
      throws TransactionException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：设置模拟对象的行为
    transaction.prepare(); // 执行prepare操作，准备事务
    doThrow(CommitConflictException.class).when(commit).commitState(context); // 设置提交处理器在提交状态时抛出提交冲突异常

    // Act // 执行阶段：调用commit操作（预期会失败）和rollback操作
    assertThatThrownBy(transaction::commit).isInstanceOf(CommitException.class); // 验证调用commit方法时会抛出CommitException
    transaction.rollback(); // 执行rollback操作

    // Assert // 断言阶段：验证执行结果
    verify(context).closeScanners(); // 验证关闭所有扫描器
    verify(commit, never()).abortState(ANY_TX_ID); // 验证提交处理器从未调用中止状态方法
    verify(commit, never()).rollbackRecords(context); // 验证提交处理器从未调用回滚记录方法
  }

  @Test // 标记为测试方法
  public void // 测试方法：验证当abortState抛出UnknownTransactionStatusException时，rollback操作会抛出RollbackException
      rollback_UnknownTransactionStatusExceptionThrownByAbortState_ShouldThrowRollbackException()
          throws TransactionException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：设置模拟对象的行为
    transaction.prepare(); // 执行prepare操作，准备事务
    when(commit.abortState(ANY_TX_ID)).thenThrow(UnknownTransactionStatusException.class); // 设置提交处理器在中止状态时抛出未知事务状态异常

    // Act Assert // 执行和断言阶段：验证是否抛出正确的异常
    assertThatThrownBy(transaction::rollback).isInstanceOf(RollbackException.class); // 验证调用rollback方法时会抛出RollbackException

    verify(context).closeScanners(); // 验证关闭所有扫描器
    verify(commit, never()).rollbackRecords(context); // 验证提交处理器从未调用回滚记录方法
  }

  @Test // 标记为测试方法
  public void rollback_CommittedStateReturnedByAbortState_ShouldThrowRollbackException() // 测试方法：验证当abortState返回已提交状态时，rollback操作会抛出RollbackException
      throws TransactionException { // 声明可能抛出的异常类型
    // Arrange // 准备阶段：设置模拟对象的行为
    transaction.prepare(); // 执行prepare操作，准备事务
    when(commit.abortState(ANY_TX_ID)).thenReturn(TransactionState.COMMITTED); // 设置提交处理器在中止状态时返回已提交状态

    // Act Assert // 执行和断言阶段：验证是否抛出正确的异常
    assertThatThrownBy(transaction::rollback).isInstanceOf(RollbackException.class); // 验证调用rollback方法时会抛出RollbackException

    verify(context).closeScanners(); // 验证关闭所有扫描器
    verify(commit, never()).rollbackRecords(context); // 验证提交处理器从未调用回滚记录方法
  }
} // 测试类结束