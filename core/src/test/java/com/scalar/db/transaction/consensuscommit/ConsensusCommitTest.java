package com.scalar.db.transaction.consensuscommit; // 基于共识提交的分布式事务实现包

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法
import static org.assertj.core.api.Assertions.assertThatCode; // 导入AssertJ的代码执行断言方法
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ的异常断言方法
import static org.mockito.ArgumentMatchers.any; // 导入Mockito的任意参数匹配器
import static org.mockito.ArgumentMatchers.anyString; // 导入Mockito的任意字符串参数匹配器
import static org.mockito.Mockito.doNothing; // 导入Mockito的doNothing方法用于设置无返回值模拟
import static org.mockito.Mockito.doThrow; // 导入Mockito的doThrow方法用于设置模拟抛出异常
import static org.mockito.Mockito.mock; // 导入Mockito的mock方法用于创建模拟对象
import static org.mockito.Mockito.never; // 导入Mockito的never验证器用于验证从未调用
import static org.mockito.Mockito.spy; // 导入Mockito的spy方法用于创建部分模拟对象
import static org.mockito.Mockito.times; // 导入Mockito的times验证器用于验证调用次数
import static org.mockito.Mockito.verify; // 导入Mockito的verify方法用于验证方法调用
import static org.mockito.Mockito.when; // 导入Mockito的when方法用于设置模拟行为

import com.scalar.db.api.ConditionBuilder; // 导入条件构建器接口
import com.scalar.db.api.CrudOperable; // 导入CRUD操作接口
import com.scalar.db.api.Delete; // 导入删除操作类
import com.scalar.db.api.Get; // 导入获取操作类
import com.scalar.db.api.Insert; // 导入插入操作类
import com.scalar.db.api.Put; // 导入放置操作类
import com.scalar.db.api.Result; // 导入结果接口
import com.scalar.db.api.Scan; // 导入扫描操作类
import com.scalar.db.api.TransactionCrudOperable; // 导入事务CRUD操作接口
import com.scalar.db.api.Update; // 导入更新操作类
import com.scalar.db.api.Upsert; // 导入插入或更新操作类
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常
import com.scalar.db.exception.transaction.CommitConflictException; // 导入提交冲突异常
import com.scalar.db.exception.transaction.CommitException; // 导入提交异常
import com.scalar.db.exception.transaction.CrudConflictException; // 导入CRUD冲突异常
import com.scalar.db.exception.transaction.CrudException; // 导入CRUD异常
import com.scalar.db.exception.transaction.UnknownTransactionStatusException; // 导入未知事务状态异常
import com.scalar.db.exception.transaction.UnsatisfiedConditionException; // 导入条件不满足异常
import com.scalar.db.io.Key; // 导入键类
import java.util.Arrays; // 导入数组工具类
import java.util.Collections; // 导入集合工具类
import java.util.List; // 导入列表接口
import java.util.Optional; // 导入可选值类
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解
import org.mockito.Mock; // 导入Mockito的Mock注解
import org.mockito.MockitoAnnotations; // 导入Mockito注解初始化类

public class ConsensusCommitTest { // ConsensusCommit类的单元测试类,用于测试基于共识提交的事务实现
  private static final String ANY_NAMESPACE = "namespace"; // 定义任意命名空间常量用于测试
  private static final String ANY_TABLE_NAME = "table"; // 定义任意表名常量用于测试
  private static final String ANY_NAME_1 = "name1"; // 定义任意名称1常量用于测试
  private static final String ANY_NAME_2 = "name2"; // 定义任意名称2常量用于测试
  private static final String ANY_NAME_3 = "name3"; // 定义任意名称3常量用于测试
  private static final String ANY_TEXT_1 = "text1"; // 定义任意文本1常量用于测试
  private static final String ANY_TEXT_2 = "text2"; // 定义任意文本2常量用于测试
  private static final String ANY_TEXT_3 = "text3"; // 定义任意文本3常量用于测试
  private static final String ANY_TEXT_4 = "text4"; // 定义任意文本4常量用于测试
  private static final String ANY_ID = "id"; // 定义任意ID常量用于测试

  private TransactionContext context; // 事务上下文对象,用于存储事务状态信息
  @Mock private Snapshot snapshot; // 使用Mock注解创建快照对象的模拟,用于存储事务读取的数据快照
  @Mock private CrudHandler crud; // 使用Mock注解创建CRUD处理器的模拟,用于处理事务的CRUD操作
  @Mock private CommitHandler commit; // 使用Mock注解创建提交处理器的模拟,用于处理事务提交逻辑
  @Mock private ConsensusCommitOperationChecker operationChecker; // 使用Mock注解创建操作检查器的模拟,用于验证操作合法性

  private ConsensusCommit consensus; // 被测试的ConsensusCommit对象实例

  @BeforeEach // 在每个测试方法执行前运行的初始化方法
  public void setUp() throws Exception { // 测试设置方法,初始化测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化所有使用Mock注解的字段

    // Arrange // 准备测试数据阶段
    context = spy(new TransactionContext(ANY_ID, snapshot, Isolation.SNAPSHOT, false, false)); // 创建事务上下文的间谍对象,使用快照隔离级别,非只读模式
    consensus = new ConsensusCommit(context, crud, commit, operationChecker, null); // 创建ConsensusCommit对象实例用于测试,不使用组提交
  }

  private Get prepareGet() { // 准备Get操作对象的辅助方法
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键
    return Get.newBuilder() // 开始构建Get操作
        .namespace(ANY_NAMESPACE) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .build(); // 构建Get操作对象
  }

  private Scan prepareScan() { // 准备Scan操作对象的辅助方法
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键
    return Scan.newBuilder() // 开始构建Scan操作
        .namespace(ANY_NAMESPACE) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .build(); // 构建Scan操作对象
  }

  private Put preparePut() { // 准备Put操作对象的辅助方法
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键
    return Put.newBuilder() // 开始构建Put操作
        .namespace(ANY_NAMESPACE) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
        .build(); // 构建Put操作对象
  }

  private Delete prepareDelete() { // 准备Delete操作对象的辅助方法
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键
    return Delete.newBuilder() // 开始构建Delete操作
        .namespace(ANY_NAMESPACE) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .build(); // 构建Delete操作对象
  }

  @Test // 标记为测试方法
  public void get_GetGiven_ShouldCallCrudHandlerGet() throws CrudException, ExecutionException { // 测试get方法:给定Get操作时应该调用CrudHandler的get方法
    // Arrange // 准备测试数据
    Get get = prepareGet(); // 准备Get操作对象
    doNothing().when(operationChecker).check(get, context); // 设置操作检查器的check方法不执行任何操作
    TransactionResult result = mock(TransactionResult.class); // 创建事务结果对象的模拟
    when(crud.get(get, context)).thenReturn(Optional.of(result)); // 设置CRUD处理器的get方法返回包含结果的可选值

    // Act // 执行被测试的操作
    Optional<Result> actual = consensus.get(get); // 调用consensus对象的get方法

    // Assert // 验证结果
    assertThat(actual).isPresent(); // 验证返回的可选值包含结果
    verify(operationChecker).check(get, context); // 验证操作检查器的check方法被调用
    verify(crud).get(get, context); // 验证CRUD处理器的get方法被调用
  }

  @Test // 标记为测试方法
  public void get_OperationCheckerThrowsExecutionException_ShouldThrowCrudException() // 测试get方法:当操作检查器抛出执行异常时应该抛出CRUD异常
      throws ExecutionException, CrudException { // 可能抛出的异常声明
    // Arrange // 准备测试数据
    Get get = prepareGet(); // 准备Get操作对象
    ExecutionException exception = new ExecutionException("operation check failed"); // 创建执行异常
    doThrow(exception).when(operationChecker).check(get, context); // 设置操作检查器的check方法抛出执行异常

    // Act Assert // 执行操作并验证异常
    assertThatThrownBy(() -> consensus.get(get)) // 验证调用get方法时抛出异常
        .isInstanceOf(CrudException.class) // 验证抛出的是CrudException类型
        .hasMessage("operation check failed. Transaction ID: " + ANY_ID) // 验证异常消息包含操作检查失败信息和事务ID
        .hasCause(exception); // 验证异常的原因是执行异常
    verify(operationChecker).check(get, context); // 验证操作检查器的check方法被调用
    verify(crud, never()).get(any(), any()); // 验证CRUD处理器的get方法从未被调用
  }

  @Test // 标记为测试方法
  public void scan_ScanGiven_ShouldCallCrudHandlerScan() throws CrudException, ExecutionException { // 测试scan方法:给定Scan操作时应该调用CrudHandler的scan方法
    // Arrange // 准备测试数据
    Scan scan = prepareScan(); // 准备Scan操作对象
    doNothing().when(operationChecker).check(scan, context); // 设置操作检查器的check方法不执行任何操作
    TransactionResult result = mock(TransactionResult.class); // 创建事务结果对象的模拟
    List<Result> results = Collections.singletonList(result); // 创建包含单个结果的列表
    when(crud.scan(scan, context)).thenReturn(results); // 设置CRUD处理器的scan方法返回结果列表

    // Act // 执行被测试的操作
    List<Result> actual = consensus.scan(scan); // 调用consensus对象的scan方法

    // Assert // 验证结果
    assertThat(actual.size()).isEqualTo(1); // 验证返回的结果列表大小为1
    verify(operationChecker).check(scan, context); // 验证操作检查器的check方法被调用
    verify(crud).scan(scan, context); // 验证CRUD处理器的scan方法被调用
  }

  @Test // 标记为测试方法
  public void scan_OperationCheckerThrowsExecutionException_ShouldThrowCrudException() // 测试scan方法:当操作检查器抛出执行异常时应该抛出CRUD异常
      throws ExecutionException, CrudException { // 可能抛出的异常声明
    // Arrange // 准备测试数据
    Scan scan = prepareScan(); // 准备Scan操作对象
    ExecutionException exception = new ExecutionException("operation check failed"); // 创建执行异常
    doThrow(exception).when(operationChecker).check(scan, context); // 设置操作检查器的check方法抛出执行异常

    // Act Assert // 执行操作并验证异常
    assertThatThrownBy(() -> consensus.scan(scan)) // 验证调用scan方法时抛出异常
        .isInstanceOf(CrudException.class) // 验证抛出的是CrudException类型
        .hasMessage("operation check failed. Transaction ID: " + ANY_ID) // 验证异常消息包含操作检查失败信息和事务ID
        .hasCause(exception); // 验证异常的原因是执行异常
    verify(operationChecker).check(scan, context); // 验证操作检查器的check方法被调用
    verify(crud, never()).scan(any(), any()); // 验证CRUD处理器的scan方法从未被调用
  }

  @Test // 标记为测试方法
  public void getScannerAndScannerOne_ShouldCallCrudHandlerGetScannerAndScannerOne() // 测试getScanner和scanner.one方法:应该调用CrudHandler的getScanner和scanner.one方法
      throws CrudException, ExecutionException { // 可能抛出的异常声明
    // Arrange // 准备测试数据
    Scan scan = prepareScan(); // 准备Scan操作对象
    doNothing().when(operationChecker).check(scan, context); // 设置操作检查器的check方法不执行任何操作
    TransactionCrudOperable.Scanner scanner = mock(TransactionCrudOperable.Scanner.class); // 创建扫描器对象的模拟
    Result result = mock(Result.class); // 创建结果对象的模拟
    when(scanner.one()).thenReturn(Optional.of(result)); // 设置扫描器的one方法返回包含结果的可选值
    when(crud.getScanner(scan, context)).thenReturn(scanner); // 设置CRUD处理器的getScanner方法返回扫描器

    // Act // 执行被测试的操作
    TransactionCrudOperable.Scanner actualScanner = consensus.getScanner(scan); // 调用consensus对象的getScanner方法
    Optional<Result> actualResult = actualScanner.one(); // 调用扫描器的one方法获取结果

    // Assert // 验证结果
    assertThat(actualResult).hasValue(result); // 验证返回的可选值包含结果
    verify(operationChecker).check(scan, context); // 验证操作检查器的check方法被调用
    verify(crud).getScanner(scan, context); // 验证CRUD处理器的getScanner方法被调用
    verify(scanner).one(); // 验证扫描器的one方法被调用
  }

  @Test // 标记为测试方法
  public void getScannerAndScannerAll_ShouldCallCrudHandlerGetScannerAndScannerAll() // 测试getScanner和scanner.all方法:应该调用CrudHandler的getScanner和scanner.all方法
      throws CrudException, ExecutionException { // 可能抛出的异常声明
    // Arrange // 准备测试数据
    Scan scan = prepareScan(); // 准备Scan操作对象
    doNothing().when(operationChecker).check(scan, context); // 设置操作检查器的check方法不执行任何操作
    TransactionCrudOperable.Scanner scanner = mock(TransactionCrudOperable.Scanner.class); // 创建扫描器对象的模拟
    Result result1 = mock(Result.class); // 创建第一个结果对象的模拟
    Result result2 = mock(Result.class); // 创建第二个结果对象的模拟
    when(scanner.all()).thenReturn(Arrays.asList(result1, result2)); // 设置扫描器的all方法返回包含两个结果的列表
    when(crud.getScanner(scan, context)).thenReturn(scanner); // 设置CRUD处理器的getScanner方法返回扫描器

    // Act // 执行被测试的操作
    TransactionCrudOperable.Scanner actualScanner = consensus.getScanner(scan); // 调用consensus对象的getScanner方法
    List<Result> actualResults = actualScanner.all(); // 调用扫描器的all方法获取所有结果

    // Assert // 验证结果
    assertThat(actualResults).containsExactly(result1, result2); // 验证返回的结果列表包含result1和result2
    verify(operationChecker).check(scan, context); // 验证操作检查器的check方法被调用
    verify(crud).getScanner(scan, context); // 验证CRUD处理器的getScanner方法被调用
    verify(scanner).all(); // 验证扫描器的all方法被调用
  }

  @Test // 标记为测试方法
  public void getScanner_OperationCheckerThrowsExecutionException_ShouldThrowCrudException() // 测试getScanner方法:当操作检查器抛出执行异常时应该抛出CRUD异常
      throws ExecutionException, CrudException { // 可能抛出的异常声明
    // Arrange // 准备测试数据
    Scan scan = prepareScan(); // 准备Scan操作对象
    ExecutionException exception = new ExecutionException("operation check failed"); // 创建执行异常
    doThrow(exception).when(operationChecker).check(scan, context); // 设置操作检查器的check方法抛出执行异常

    // Act Assert // 执行操作并验证异常
    assertThatThrownBy(() -> consensus.getScanner(scan)) // 验证调用getScanner方法时抛出异常
        .isInstanceOf(CrudException.class) // 验证抛出的是CrudException类型
        .hasMessage("operation check failed. Transaction ID: " + ANY_ID) // 验证异常消息包含操作检查失败信息和事务ID
        .hasCause(exception); // 验证异常的原因是执行异常
    verify(operationChecker).check(scan, context); // 验证操作检查器的check方法被调用
    verify(crud, never()).getScanner(any(), any()); // 验证CRUD处理器的getScanner方法从未被调用
  }

  @Test // 标记为测试方法
  public void put_PutGiven_ShouldCallCrudHandlerPut() throws ExecutionException, CrudException { // 测试put方法:给定Put操作时应该调用CrudHandler的put方法
    // Arrange // 准备测试数据
    Put put = preparePut(); // 准备Put操作对象
    doNothing().when(crud).put(put, context); // 设置CRUD处理器的put方法不执行任何操作

    // Act // 执行被测试的操作
    consensus.put(put); // 调用consensus对象的put方法

    // Assert // 验证结果
    verify(crud).put(put, context); // 验证CRUD处理器的put方法被调用
    verify(operationChecker).check(put); // 验证操作检查器的check方法被调用
  }

  @Test // 标记为测试方法
  public void put_TwoPutsGiven_ShouldCallCrudHandlerPutTwice() // 测试put方法:给定两个Put操作时应该调用CrudHandler的put方法两次
      throws ExecutionException, CrudException { // 可能抛出的异常声明
    // Arrange // 准备测试数据
    Put put = preparePut(); // 准备Put操作对象
    doNothing().when(crud).put(put, context); // 设置CRUD处理器的put方法不执行任何操作

    // Act // 执行被测试的操作
    consensus.put(Arrays.asList(put, put)); // 调用consensus对象的put方法,传入包含两个Put操作的列表

    // Assert // 验证结果
    verify(crud, times(2)).put(put, context); // 验证CRUD处理器的put方法被调用两次
    verify(operationChecker, times(2)).check(put); // 验证操作检查器的check方法被调用两次
  }

  @Test // 标记为测试方法
  public void delete_DeleteGiven_ShouldCallCrudHandlerDelete() // 测试delete方法:给定Delete操作时应该调用CrudHandler的delete方法
      throws CrudException, ExecutionException { // 可能抛出的异常声明
    // Arrange // 准备测试数据
    Delete delete = prepareDelete(); // 准备Delete操作对象
    doNothing().when(crud).delete(delete, context); // 设置CRUD处理器的delete方法不执行任何操作

    // Act // 执行被测试的操作
    consensus.delete(delete); // 调用consensus对象的delete方法

    // Assert // 验证结果
    verify(crud).delete(delete, context); // 验证CRUD处理器的delete方法被调用
    verify(operationChecker).check(delete); // 验证操作检查器的check方法被调用
  }

  @Test // 标记为测试方法
  public void delete_TwoDeletesGiven_ShouldCallCrudHandlerDeleteTwice() // 测试delete方法:给定两个Delete操作时应该调用CrudHandler的delete方法两次
      throws ExecutionException, CrudException { // 可能抛出的异常声明
    // Arrange // 准备测试数据
    Delete delete = prepareDelete(); // 准备Delete操作对象
    doNothing().when(crud).delete(delete, context); // 设置CRUD处理器的delete方法不执行任何操作

    // Act // 执行被测试的操作
    consensus.delete(Arrays.asList(delete, delete)); // 调用consensus对象的delete方法,传入包含两个Delete操作的列表

    // Assert // 验证结果
    verify(crud, times(2)).delete(delete, context); // 验证CRUD处理器的delete方法被调用两次
    verify(operationChecker, times(2)).check(delete); // 验证操作检查器的check方法被调用两次
  }

  @Test // 标记为测试方法
  public void insert_InsertGiven_ShouldCallCrudHandlerPut() // 测试insert方法:给定Insert操作时应该调用CrudHandler的put方法
      throws CrudException, ExecutionException { // 可能抛出的异常声明
    // Arrange // 准备测试数据
    Insert insert = // 创建Insert操作对象
        Insert.newBuilder() // 开始构建Insert操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Insert操作对象

    // Act // 执行被测试的操作
    consensus.insert(insert); // 调用consensus对象的insert方法

    // Assert // 验证结果
    Put expectedPut = // 构建预期的Put操作对象
        Put.newBuilder() // 开始构建Put操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .enableInsertMode() // 启用插入模式,确保只插入不更新
            .build(); // 构建Put操作对象
    verify(crud).put(expectedPut, context); // 验证CRUD处理器的put方法被调用,参数为预期的Put操作
    verify(operationChecker).check(expectedPut); // 验证操作检查器的check方法被调用,参数为预期的Put操作
  }

  @Test // 标记为测试方法
  public void upsert_UpsertGiven_ShouldCallCrudHandlerPut() // 测试upsert方法:给定Upsert操作时应该调用CrudHandler的put方法
      throws CrudException, ExecutionException { // 可能抛出的异常声明
    // Arrange // 准备测试数据
    Upsert upsert = // 创建Upsert操作对象
        Upsert.newBuilder() // 开始构建Upsert操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Upsert操作对象

    // Act // 执行被测试的操作
    consensus.upsert(upsert); // 调用consensus对象的upsert方法

    // Assert // 验证结果
    Put expectedPut = // 构建预期的Put操作对象
        Put.newBuilder() // 开始构建Put操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .enableImplicitPreRead() // 启用隐式预读,用于upsert操作
            .build(); // 构建Put操作对象
    verify(crud).put(expectedPut, context); // 验证CRUD处理器的put方法被调用,参数为预期的Put操作
    verify(operationChecker).check(expectedPut); // 验证操作检查器的check方法被调用,参数为预期的Put操作
  }

  @Test // 标记为测试方法
  public void update_UpdateWithoutConditionGiven_ShouldCallCrudHandlerPut() // 测试update方法:给定无条件的Update操作时应该调用CrudHandler的put方法
      throws CrudException, ExecutionException { // 可能抛出的异常声明
    // Arrange // 准备测试数据
    Update update = // 创建Update操作对象
        Update.newBuilder() // 开始构建Update操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Update操作对象

    // Act // 执行被测试的操作
    consensus.update(update); // 调用consensus对象的update方法

    // Assert // 验证结果
    Put expectedPut = // 构建预期的Put操作对象
        Put.newBuilder() // 开始构建Put操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .condition(ConditionBuilder.putIfExists()) // 设置条件为记录存在时才更新
            .enableImplicitPreRead() // 启用隐式预读,用于update操作
            .build(); // 构建Put操作对象
    verify(crud).put(expectedPut, context); // 验证CRUD处理器的put方法被调用,参数为预期的Put操作
    verify(operationChecker).check(expectedPut); // 验证操作检查器的check方法被调用,参数为预期的Put操作
  }

  @Test // 标记为测试方法
  public void update_UpdateWithConditionGiven_ShouldCallCrudHandlerPut() // 测试update方法:给定带条件的Update操作时应该调用CrudHandler的put方法
      throws CrudException, ExecutionException { // 可能抛出的异常声明
    // Arrange // 准备测试数据
    Update update = // 创建Update操作对象
        Update.newBuilder() // 开始构建Update操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_4) // 设置文本值为text4
            .condition( // 设置更新条件
                ConditionBuilder.updateIf( // 使用updateIf条件构建器
                        ConditionBuilder.column(ANY_NAME_3).isEqualToText(ANY_TEXT_3)) // 当列值等于text3时
                    .build()) // 构建条件
            .build(); // 构建Update操作对象

    // Act // 执行被测试的操作
    consensus.update(update); // 调用consensus对象的update方法

    // Assert // 验证结果
    Put expectedPut = // 构建预期的Put操作对象
        Put.newBuilder() // 开始构建Put操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_4) // 设置文本值为text4
            .condition( // 设置Put条件
                ConditionBuilder.putIf( // 使用putIf条件构建器
                        ConditionBuilder.column(ANY_NAME_3).isEqualToText(ANY_TEXT_3)) // 当列值等于text3时
                    .build()) // 构建条件
            .enableImplicitPreRead() // 启用隐式预读,用于update操作
            .build(); // 构建Put操作对象
    verify(crud).put(expectedPut, context); // 验证CRUD处理器的put方法被调用,参数为预期的Put操作
    verify(operationChecker).check(expectedPut); // 验证操作检查器的check方法被调用,参数为预期的Put操作
  }

  @Test // 标记为测试方法
  public void // 测试update方法:给定无条件的Update操作且CrudHandler抛出UnsatisfiedConditionException时不应该做任何操作
      update_UpdateWithoutConditionGivenAndUnsatisfiedConditionExceptionThrownByCrudHandler_ShouldDoNothing()
          throws CrudException { // 可能抛出的异常声明
    // Arrange // 准备测试数据
    Update update = // 创建Update操作对象
        Update.newBuilder() // 开始构建Update操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Update操作对象
    Put put = // 创建Put操作对象
        Put.newBuilder() // 开始构建Put操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .condition(ConditionBuilder.putIfExists()) // 设置条件为记录存在时才更新
            .enableImplicitPreRead() // 启用隐式预读,用于update操作
            .build(); // 构建Put操作对象

    doThrow(UnsatisfiedConditionException.class).when(crud).put(put, context); // 设置CRUD处理器的put方法抛出UnsatisfiedConditionException

    // Act Assert // 执行操作并验证不抛出异常
    assertThatCode(() -> consensus.update(update)).doesNotThrowAnyException(); // 验证调用update方法时不抛出任何异常
  }

  @Test // 标记为测试方法
  public void // 测试update方法:给定带UpdateIf条件的Update操作且CrudHandler抛出UnsatisfiedConditionException时应该抛出UnsatisfiedConditionException
      update_UpdateWithUpdateIfConditionGivenAndUnsatisfiedConditionExceptionThrownByCrudHandler_ShouldThrowUnsatisfiedConditionException()
          throws CrudException { // 可能抛出的异常声明
    // Arrange // 准备测试数据
    Update update = // 创建Update操作对象
        Update.newBuilder() // 开始构建Update操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_4) // 设置文本值为text4
            .condition( // 设置更新条件
                ConditionBuilder.updateIf( // 使用updateIf条件构建器
                        ConditionBuilder.column(ANY_NAME_3).isEqualToText(ANY_TEXT_3)) // 当列值等于text3时
                    .build()) // 构建条件
            .build(); // 构建Update操作对象
    Put put = // 创建Put操作对象
        Put.newBuilder() // 开始构建Put操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_4) // 设置文本值为text4
            .condition( // 设置Put条件
                ConditionBuilder.putIf( // 使用putIf条件构建器
                        ConditionBuilder.column(ANY_NAME_3).isEqualToText(ANY_TEXT_3)) // 当列值等于text3时
                    .build()) // 构建条件
            .enableImplicitPreRead() // 启用隐式预读,用于update操作
            .build(); // 构建Put操作对象

    UnsatisfiedConditionException unsatisfiedConditionException = // 创建UnsatisfiedConditionException模拟对象
        mock(UnsatisfiedConditionException.class); // 创建模拟对象
    when(unsatisfiedConditionException.getMessage()).thenReturn("PutIf"); // 设置异常消息为"PutIf"
    doThrow(unsatisfiedConditionException).when(crud).put(put, context); // 设置CRUD处理器的put方法抛出UnsatisfiedConditionException

    // Act Assert // 执行操作并验证异常
    assertThatThrownBy(() -> consensus.update(update)) // 验证调用update方法时抛出异常
        .isInstanceOf(UnsatisfiedConditionException.class) // 验证抛出的是UnsatisfiedConditionException类型
        .hasMessageContaining("UpdateIf") // 验证异常消息包含"UpdateIf"
        .hasMessageNotContaining("PutIf"); // 验证异常消息不包含"PutIf"(应该被替换为UpdateIf)
  }

  @Test // 标记为测试方法
  public void // 测试update方法:给定带UpdateIfExists条件的Update操作且CrudHandler抛出UnsatisfiedConditionException时应该抛出UnsatisfiedConditionException
      update_UpdateWithUpdateIfExistsConditionGivenAndUnsatisfiedConditionExceptionThrownByCrudHandler_ShouldThrowUnsatisfiedConditionException()
          throws CrudException { // 可能抛出的异常声明
    // Arrange // 准备测试数据
    Update update = // 创建Update操作对象
        Update.newBuilder() // 开始构建Update操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_4) // 设置文本值为text4
            .condition(ConditionBuilder.updateIfExists()) // 设置条件为记录存在时才更新
            .build(); // 构建Update操作对象
    Put put = // 创建Put操作对象
        Put.newBuilder() // 开始构建Put操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_4) // 设置文本值为text4
            .condition(ConditionBuilder.putIfExists()) // 设置条件为记录存在时才更新
            .enableImplicitPreRead() // 启用隐式预读,用于update操作
            .build(); // 构建Put操作对象

    UnsatisfiedConditionException unsatisfiedConditionException = // 创建UnsatisfiedConditionException模拟对象
        mock(UnsatisfiedConditionException.class); // 创建模拟对象
    when(unsatisfiedConditionException.getMessage()).thenReturn("PutIfExists"); // 设置异常消息为"PutIfExists"
    doThrow(unsatisfiedConditionException).when(crud).put(put, context); // 设置CRUD处理器的put方法抛出UnsatisfiedConditionException

    // Act Assert // 执行操作并验证异常
    assertThatThrownBy(() -> consensus.update(update)) // 验证调用update方法时抛出异常
        .isInstanceOf(UnsatisfiedConditionException.class) // 验证抛出的是UnsatisfiedConditionException类型
        .hasMessageContaining("UpdateIfExists") // 验证异常消息包含"UpdateIfExists"
        .hasMessageNotContaining("PutIfExists"); // 验证异常消息不包含"PutIfExists"(应该被替换为UpdateIfExists)
  }

  @Test // 标记为测试方法
  public void mutate_MutationsGiven_ShouldCallCrudHandlerPutAndDelete() // 测试mutate方法:给定多个变更操作时应该调用CrudHandler的put和delete方法
      throws CrudException, ExecutionException { // 可能抛出的异常声明
    // Arrange // 准备测试数据
    Put put = // 创建Put操作对象
        Put.newBuilder() // 开始构建Put操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Put操作对象
    Insert insert = // 创建Insert操作对象
        Insert.newBuilder() // 开始构建Insert操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_2)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Insert操作对象
    Upsert upsert = // 创建Upsert操作对象
        Upsert.newBuilder() // 开始构建Upsert操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_3)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Upsert操作对象
    Update update = // 创建Update操作对象
        Update.newBuilder() // 开始构建Update操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_4)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Update操作对象
    Delete delete = // 创建Delete操作对象
        Delete.newBuilder() // 开始构建Delete操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .build(); // 构建Delete操作对象

    // Act // 执行被测试的操作
    consensus.mutate(Arrays.asList(put, insert, upsert, update, delete)); // 调用consensus对象的mutate方法,传入包含多个操作的列表

    // Assert // 验证结果
    Put expectedPutFromInsert = // 构建从Insert转换的预期Put操作对象
        Put.newBuilder() // 开始构建Put操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_2)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .enableInsertMode() // 启用插入模式,确保只插入不更新
            .build(); // 构建Put操作对象
    Put expectedPutFromUpsert = // 构建从Upsert转换的预期Put操作对象
        Put.newBuilder() // 开始构建Put操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_3)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .enableImplicitPreRead() // 启用隐式预读,用于upsert操作
            .build(); // 构建Put操作对象
    Put expectedPutFromUpdate = // 构建从Update转换的预期Put操作对象
        Put.newBuilder() // 开始构建Put操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_4)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .condition(ConditionBuilder.putIfExists()) // 设置条件为记录存在时才更新
            .enableImplicitPreRead() // 启用隐式预读,用于update操作
            .build(); // 构建Put操作对象

    verify(crud).put(put, context); // 验证CRUD处理器的put方法被调用,参数为Put操作
    verify(crud).put(expectedPutFromInsert, context); // 验证CRUD处理器的put方法被调用,参数为从Insert转换的Put操作
    verify(crud).put(expectedPutFromUpsert, context); // 验证CRUD处理器的put方法被调用,参数为从Upsert转换的Put操作
    verify(crud).put(expectedPutFromUpdate, context); // 验证CRUD处理器的put方法被调用,参数为从Update转换的Put操作
    verify(crud).delete(delete, context); // 验证CRUD处理器的delete方法被调用,参数为Delete操作
    verify(operationChecker).check(put); // 验证操作检查器的check方法被调用,参数为Put操作
    verify(operationChecker).check(expectedPutFromInsert); // 验证操作检查器的check方法被调用,参数为从Insert转换的Put操作
    verify(operationChecker).check(expectedPutFromUpsert); // 验证操作检查器的check方法被调用,参数为从Upsert转换的Put操作
    verify(operationChecker).check(expectedPutFromUpdate); // 验证操作检查器的check方法被调用,参数为从Update转换的Put操作
    verify(operationChecker).check(delete); // 验证操作检查器的check方法被调用,参数为Delete操作
  }

  @Test // 标记为测试方法
  public void mutate_EmptyMutationsGiven_ShouldThrowIllegalArgumentException() { // 测试mutate方法:给定空的变更操作列表时应该抛出IllegalArgumentException
    // Arrange // 准备测试数据

    // Act Assert // 执行操作并验证异常
    assertThatThrownBy(() -> consensus.mutate(Collections.emptyList())) // 验证调用mutate方法时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的是IllegalArgumentException类型
  }

  @Test // 标记为测试方法
  public void batch_OperationsGiven_ShouldCallCrudHandlerProperly() // 测试batch方法:给定多个操作时应该正确调用CrudHandler
      throws CrudException, ExecutionException { // 可能抛出的异常声明
    // Arrange // 准备测试数据
    Get get = prepareGet(); // 准备Get操作对象
    Scan scan = prepareScan(); // 准备Scan操作对象
    Put put = // 创建Put操作对象
        Put.newBuilder() // 开始构建Put操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Put操作对象
    Insert insert = // 创建Insert操作对象
        Insert.newBuilder() // 开始构建Insert操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_2)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Insert操作对象
    Upsert upsert = // 创建Upsert操作对象
        Upsert.newBuilder() // 开始构建Upsert操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_3)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Upsert操作对象
    Update update = // 创建Update操作对象
        Update.newBuilder() // 开始构建Update操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_4)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Update操作对象
    Delete delete = // 创建Delete操作对象
        Delete.newBuilder() // 开始构建Delete操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .build(); // 构建Delete操作对象

    TransactionResult result1 = mock(TransactionResult.class); // 创建第一个事务结果对象的模拟
    TransactionResult result2 = mock(TransactionResult.class); // 创建第二个事务结果对象的模拟
    TransactionResult result3 = mock(TransactionResult.class); // 创建第三个事务结果对象的模拟

    when(crud.get(get, context)).thenReturn(Optional.of(result1)); // 设置CRUD处理器的get方法返回包含result1的可选值
    when(crud.scan(scan, context)).thenReturn(Arrays.asList(result2, result3)); // 设置CRUD处理器的scan方法返回包含result2和result3的列表

    // Act // 执行被测试的操作
    List<CrudOperable.BatchResult> results = // 批量执行操作并返回结果
        consensus.batch(Arrays.asList(get, scan, put, insert, upsert, update, delete)); // 调用consensus对象的batch方法,传入包含多个操作的列表

    // Assert // 验证结果
    Put expectedPutFromInsert = // 构建从Insert转换的预期Put操作对象
        Put.newBuilder() // 开始构建Put操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_2)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .enableInsertMode() // 启用插入模式,确保只插入不更新
            .build(); // 构建Put操作对象
    Put expectedPutFromUpsert = // 构建从Upsert转换的预期Put操作对象
        Put.newBuilder() // 开始构建Put操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_3)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .enableImplicitPreRead() // 启用隐式预读,用于upsert操作
            .build(); // 构建Put操作对象
    Put expectedPutFromUpdate = // 构建从Update转换的预期Put操作对象
        Put.newBuilder() // 开始构建Put操作
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_4)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .condition(ConditionBuilder.putIfExists()) // 设置条件为记录存在时才更新
            .enableImplicitPreRead() // 启用隐式预读,用于update操作
            .build(); // 构建Put操作对象

    verify(crud).get(get, context); // 验证CRUD处理器的get方法被调用,参数为Get操作
    verify(crud).scan(scan, context); // 验证CRUD处理器的scan方法被调用,参数为Scan操作
    verify(crud).put(put, context); // 验证CRUD处理器的put方法被调用,参数为Put操作
    verify(crud).put(expectedPutFromInsert, context); // 验证CRUD处理器的put方法被调用,参数为从Insert转换的Put操作
    verify(crud).put(expectedPutFromUpsert, context); // 验证CRUD处理器的put方法被调用,参数为从Upsert转换的Put操作
    verify(crud).put(expectedPutFromUpdate, context); // 验证CRUD处理器的put方法被调用,参数为从Update转换的Put操作
    verify(crud).delete(delete, context); // 验证CRUD处理器的delete方法被调用,参数为Delete操作
    verify(operationChecker).check(put); // 验证操作检查器的check方法被调用,参数为Put操作
    verify(operationChecker).check(expectedPutFromInsert); // 验证操作检查器的check方法被调用,参数为从Insert转换的Put操作
    verify(operationChecker).check(expectedPutFromUpsert); // 验证操作检查器的check方法被调用,参数为从Upsert转换的Put操作
    verify(operationChecker).check(expectedPutFromUpdate); // 验证操作检查器的check方法被调用,参数为从Update转换的Put操作
    verify(operationChecker).check(delete); // 验证操作检查器的check方法被调用,参数为Delete操作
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
  public void batch_EmptyOperationsGiven_ShouldThrowIllegalArgumentException() { // 测试batch方法:给定空的操作列表时应该抛出IllegalArgumentException
    // Arrange // 准备测试数据

    // Act Assert // 执行操作并验证异常
    assertThatThrownBy(() -> consensus.batch(Collections.emptyList())) // 验证调用batch方法时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的是IllegalArgumentException类型
  }

  @Test // 标记为测试方法
  public void commit_ProcessedCrudGiven_ShouldCommitWithSnapshot() // 测试commit方法:给定已处理的CRUD操作时应该使用快照提交
      throws CommitException, UnknownTransactionStatusException, CrudException { // 可能抛出的异常声明
    // Arrange // 准备测试数据
    doNothing().when(commit).commit(any(TransactionContext.class)); // 设置提交处理器的commit方法不执行任何操作

    // Act // 执行被测试的操作
    consensus.commit(); // 调用consensus对象的commit方法

    // Assert // 验证结果
    verify(context).areAllScannersClosed(); // 验证事务上下文的areAllScannersClosed方法被调用,检查所有扫描器是否已关闭
    verify(crud).readIfImplicitPreReadEnabled(context); // 验证CRUD处理器的readIfImplicitPreReadEnabled方法被调用,如果启用了隐式预读则执行读取
    verify(crud).waitForRecoveryCompletionIfNecessary(context); // 验证CRUD处理器的waitForRecoveryCompletionIfNecessary方法被调用,等待恢复完成(如果需要)
    verify(commit).commit(context); // 验证提交处理器的commit方法被调用,提交事务
  }

  @Test // 标记为测试方法
  public void commit_ProcessedCrudGiven_InReadOnlyMode_ShouldCommitWithSnapshot() // 测试commit方法:在只读模式下给定已处理的CRUD操作时应该使用快照提交
      throws CommitException, UnknownTransactionStatusException, CrudException { // 可能抛出的异常声明
    // Arrange // 准备测试数据
    doNothing().when(commit).commit(any(TransactionContext.class)); // 设置提交处理器的commit方法不执行任何操作
    context = spy(new TransactionContext(ANY_ID, snapshot, Isolation.SNAPSHOT, true, false)); // 创建只读模式的事务上下文间谍对象
    consensus = new ConsensusCommit(context, crud, commit, operationChecker, null); // 创建ConsensusCommit对象实例,使用只读事务上下文

    // Act // 执行被测试的操作
    consensus.commit(); // 调用consensus对象的commit方法

    // Assert // 验证结果
    verify(context).areAllScannersClosed(); // 验证事务上下文的areAllScannersClosed方法被调用,检查所有扫描器是否已关闭
    verify(crud).readIfImplicitPreReadEnabled(context); // 验证CRUD处理器的readIfImplicitPreReadEnabled方法被调用,如果启用了隐式预读则执行读取
    verify(crud).waitForRecoveryCompletionIfNecessary(context); // 验证CRUD处理器的waitForRecoveryCompletionIfNecessary方法被调用,等待恢复完成(如果需要)
    verify(commit).commit(context); // 验证提交处理器的commit方法被调用,提交事务
  }

  @Test // 标记为测试方法
  public void // 测试commit方法:给定已处理的CRUD操作且在隐式预读时抛出CrudConflictException时应该抛出CommitConflictException
      commit_ProcessedCrudGiven_CrudConflictExceptionThrownWhileImplicitPreRead_ShouldThrowCommitConflictException()
          throws CrudException { // 可能抛出的异常声明
    // Arrange // 准备测试数据
    doThrow(CrudConflictException.class).when(crud).readIfImplicitPreReadEnabled(context); // 设置CRUD处理器的readIfImplicitPreReadEnabled方法抛出CrudConflictException

    // Act Assert // 执行操作并验证异常
    assertThatThrownBy(() -> consensus.commit()).isInstanceOf(CommitConflictException.class); // 验证调用commit方法时抛出CommitConflictException
  }

  @Test // 标记为测试方法
  public void // 测试commit方法:给定已处理的CRUD操作且在隐式预读时抛出CrudException时应该抛出CommitException
      commit_ProcessedCrudGiven_CrudExceptionThrownWhileImplicitPreRead_ShouldThrowCommitException()
          throws CrudException { // 可能抛出的异常声明
    // Arrange // 准备测试数据
    doThrow(CrudException.class).when(crud).readIfImplicitPreReadEnabled(context); // 设置CRUD处理器的readIfImplicitPreReadEnabled方法抛出CrudException

    // Act Assert // 执行操作并验证异常
    assertThatThrownBy(() -> consensus.commit()).isInstanceOf(CommitException.class); // 验证调用commit方法时抛出CommitException
  }

  @Test // 标记为测试方法
  public void commit_ScannerNotClosed_ShouldThrowIllegalStateException() { // 测试commit方法:当扫描器未关闭时应该抛出IllegalStateException
    // Arrange // 准备测试数据
    when(context.areAllScannersClosed()).thenReturn(false); // 设置事务上下文的areAllScannersClosed方法返回false,表示扫描器未关闭

    // Act Assert // 执行操作并验证异常
    assertThatThrownBy(() -> consensus.commit()).isInstanceOf(IllegalStateException.class); // 验证调用commit方法时抛出IllegalStateException
  }

  @Test // 标记为测试方法
  public void // 测试commit方法:当CrudHandler的waitForRecoveryCompletionIfNecessary方法抛出CrudConflictException时应该抛出CommitConflictException
      commit_CrudConflictExceptionThrownByCrudHandlerWaitForRecoveryCompletionIfNecessary_ShouldThrowCommitConflictException()
          throws CrudException { // 可能抛出的异常声明
    // Arrange // 准备测试数据
    CrudConflictException crudConflictException = mock(CrudConflictException.class); // 创建CrudConflictException模拟对象
    when(crudConflictException.getMessage()).thenReturn("error"); // 设置异常消息为"error"
    doThrow(crudConflictException).when(crud).waitForRecoveryCompletionIfNecessary(context); // 设置CRUD处理器的waitForRecoveryCompletionIfNecessary方法抛出CrudConflictException

    // Act Assert // 执行操作并验证异常
    assertThatThrownBy(() -> consensus.commit()).isInstanceOf(CommitConflictException.class); // 验证调用commit方法时抛出CommitConflictException
  }

  @Test // 标记为测试方法
  public void // 测试commit方法:当CrudHandler的waitForRecoveryCompletionIfNecessary方法抛出CrudException时应该抛出CommitException
      commit_CrudExceptionThrownByCrudHandlerWaitForRecoveryCompletionIfNecessary_ShouldThrowCommitException()
          throws CrudException { // 可能抛出的异常声明
    // Arrange // 准备测试数据
    CrudException crudException = mock(CrudException.class); // 创建CrudException模拟对象
    when(crudException.getMessage()).thenReturn("error"); // 设置异常消息为"error"
    doThrow(crudException).when(crud).waitForRecoveryCompletionIfNecessary(context); // 设置CRUD处理器的waitForRecoveryCompletionIfNecessary方法抛出CrudException

    // Act Assert // 执行操作并验证异常
    assertThatThrownBy(() -> consensus.commit()).isInstanceOf(CommitException.class); // 验证调用commit方法时抛出CommitException
  }

  @Test // 标记为测试方法
  public void rollback_ShouldDoNothing() throws CrudException, UnknownTransactionStatusException { // 测试rollback方法:应该什么都不做
    // Arrange // 准备测试数据

    // Act // 执行被测试的操作
    consensus.rollback(); // 调用consensus对象的rollback方法

    // Assert // 验证结果
    verify(context).closeScanners(); // 验证事务上下文的closeScanners方法被调用,关闭所有扫描器
    verify(commit, never()).rollbackRecords(any(TransactionContext.class)); // 验证提交处理器的rollbackRecords方法从未被调用
    verify(commit, never()).abortState(anyString()); // 验证提交处理器的abortState方法从未被调用
  }

  @Test // 标记为测试方法
  public void rollback_WithGroupCommitter_ShouldRemoveTxFromGroupCommitter() // 测试rollback方法:使用组提交器时应该从事务组中移除该事务
      throws CrudException, UnknownTransactionStatusException { // 可能抛出的异常声明
    // Arrange // 准备测试数据
    CoordinatorGroupCommitter groupCommitter = mock(CoordinatorGroupCommitter.class); // 创建协调器组提交器模拟对象
    ConsensusCommit consensusWithGroupCommit = // 创建使用组提交的ConsensusCommit对象
        new ConsensusCommit(context, crud, commit, operationChecker, groupCommitter); // 传入组提交器

    // Act // 执行被测试的操作
    consensusWithGroupCommit.rollback(); // 调用consensusWithGroupCommit对象的rollback方法

    // Assert // 验证结果
    verify(context).closeScanners(); // 验证事务上下文的closeScanners方法被调用,关闭所有扫描器
    verify(groupCommitter).remove(ANY_ID); // 验证组提交器的remove方法被调用,从事务组中移除该事务
    verify(commit, never()).rollbackRecords(context); // 验证提交处理器的rollbackRecords方法从未被调用
    verify(commit, never()).abortState(anyString()); // 验证提交处理器的abortState方法从未被调用
  }

  @Test // 标记为测试方法
  public void rollback_WithGroupCommitter_InReadOnlyMode_ShouldNotRemoveTxFromGroupCommitter() // 测试rollback方法:在只读模式下使用组提交器时不应该从事务组中移除该事务
      throws CrudException, UnknownTransactionStatusException { // 可能抛出的异常声明
    // Arrange // 准备测试数据
    context = spy(new TransactionContext(ANY_ID, snapshot, Isolation.SNAPSHOT, true, false)); // 创建只读模式的事务上下文间谍对象
    CoordinatorGroupCommitter groupCommitter = mock(CoordinatorGroupCommitter.class); // 创建协调器组提交器模拟对象
    ConsensusCommit consensusWithGroupCommit = // 创建使用组提交的ConsensusCommit对象
        new ConsensusCommit(context, crud, commit, operationChecker, groupCommitter); // 传入组提交器

    // Act // 执行被测试的操作
    consensusWithGroupCommit.rollback(); // 调用consensusWithGroupCommit对象的rollback方法

    // Assert // 验证结果
    verify(context).closeScanners(); // 验证事务上下文的closeScanners方法被调用,关闭所有扫描器
    verify(groupCommitter, never()).remove(anyString()); // 验证组提交器的remove方法从未被调用,只读事务不应该被移除
    verify(commit, never()).rollbackRecords(any(TransactionContext.class)); // 验证提交处理器的rollbackRecords方法从未被调用
    verify(commit, never()).abortState(anyString()); // 验证提交处理器的abortState方法从未被调用
  }
}