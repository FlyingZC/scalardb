/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package com.scalar.db.transaction.singlecrudoperation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.scalar.db.api.ConditionBuilder;
import com.scalar.db.api.Consistency;
import com.scalar.db.api.CrudOperable;
import com.scalar.db.api.Delete;
import com.scalar.db.api.DistributedStorage;
import com.scalar.db.api.Get;
import com.scalar.db.api.Insert;
import com.scalar.db.api.Put;
import com.scalar.db.api.Result;
import com.scalar.db.api.Scan;
import com.scalar.db.api.Scanner;
import com.scalar.db.api.TransactionManagerCrudOperable;
import com.scalar.db.api.Update;
import com.scalar.db.api.Upsert;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.exception.storage.NoMutationException;
import com.scalar.db.exception.transaction.CrudConflictException;
import com.scalar.db.exception.transaction.CrudException;
import com.scalar.db.exception.transaction.TransactionException;
import com.scalar.db.exception.transaction.UnsatisfiedConditionException;
import com.scalar.db.io.Key;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class SingleCrudOperationTransactionManagerTest { // 单次CRUD操作事务管理器测试类，验证SingleCrudOperationTransactionManager的各种CRUD操作行为，包括Get、Scan、Put、Insert、Upsert、Update、Delete、Mutate和Batch操作的正确性、异常处理和边界条件

  @Mock private DistributedStorage storage; // 模拟的分布式存储对象，用于测试时模拟底层存储行为
  @Mock private DatabaseConfig databaseConfig; // 模拟的数据库配置对象，用于初始化事务管理器

  private SingleCrudOperationTransactionManager transactionManager; // 被测试的单次CRUD操作事务管理器实例，负责将每个CRUD操作转换为对底层存储的调用

  @BeforeEach
  public void setUp() throws Exception { // 测试前置设置方法，在每个测试方法执行前初始化Mock对象和事务管理器实例
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解，自动注入@Mock标记的字段
    transactionManager = new SingleCrudOperationTransactionManager(databaseConfig, storage); // 创建事务管理器实例，传入配置和存储对象
  }

  @Test
  public void begin_ShouldThrowUnsupportedOperationException() { // 测试begin方法应该抛出不支持操作异常，因为单次CRUD操作不支持事务begin
    // Arrange // 准备阶段，无需额外准备

    // Act Assert // 执行并断言
    assertThatThrownBy(() -> transactionManager.begin()) // 调用无参begin方法，验证抛出异常
        .isInstanceOf(UnsupportedOperationException.class); // 断言抛出UnsupportedOperationException异常
    assertThatThrownBy(() -> transactionManager.begin("id")) // 调用带ID参数的begin方法，验证抛出异常
        .isInstanceOf(UnsupportedOperationException.class); // 断言抛出UnsupportedOperationException异常
    assertThatThrownBy(() -> transactionManager.start()) // 调用无参start方法，验证抛出异常
        .isInstanceOf(UnsupportedOperationException.class); // 断言抛出UnsupportedOperationException异常
    assertThatThrownBy(() -> transactionManager.start("id")) // 调用带ID参数的start方法，验证抛出异常
        .isInstanceOf(UnsupportedOperationException.class); // 断言抛出UnsupportedOperationException异常
  }

  @Test
  public void resume_ShouldThrowUnsupportedOperationException() { // 测试resume方法应该抛出不支持操作异常，因为单次CRUD操作不支持事务恢复
    // Arrange // 准备阶段，无需额外准备

    // Act Assert // 执行并断言
    assertThatThrownBy(() -> transactionManager.resume("id")) // 调用resume方法，验证抛出异常
        .isInstanceOf(UnsupportedOperationException.class); // 断言抛出UnsupportedOperationException异常
  }

  @Test
  public void get_ShouldReturnResult() throws ExecutionException, TransactionException { // 测试get操作应该返回正确的结果，验证事务管理器将Get操作转换为存储层的Get调用并返回结果
    // Arrange // 准备阶段
    Get get = // 创建Get操作对象，指定命名空间、表名和分区键
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("id", 0)).build();
    Get getWithLinearizableConsistency = // 创建具有线性一致性级别的Get操作，确保读取一致性
        Get.newBuilder(get).consistency(com.scalar.db.api.Consistency.LINEARIZABLE).build();

    Result result = mock(Result.class); // 模拟查询结果对象
    when(storage.get(getWithLinearizableConsistency)).thenReturn(Optional.of(result)); // 设置Mock行为，当调用存储层get时返回结果

    // Act // 执行阶段
    Optional<Result> actual = transactionManager.get(get); // 调用事务管理器的get方法

    // Assert // 断言阶段
    verify(storage).get(getWithLinearizableConsistency); // 验证存储层的get方法被调用，且参数正确
    assertThat(actual).isEqualTo(Optional.of(result)); // 断言返回的结果与预期一致
  }

  @Test
  public void get_ExecutionExceptionThrownByStorage_ShouldThrowCrudException() // 测试当存储层抛出ExecutionException时，get操作应该抛出CrudException
      throws ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Get get = // 创建Get操作对象
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("id", 0)).build();
    Get getWithLinearizableConsistency = // 创建具有线性一致性级别的Get操作
        Get.newBuilder(get).consistency(Consistency.LINEARIZABLE).build();

    ExecutionException exception = new ExecutionException("error"); // 创建执行异常对象
    when(storage.get(getWithLinearizableConsistency)).thenThrow(exception); // 设置Mock行为，当调用存储层get时抛出异常

    // Act Assert // 执行并断言
    assertThatThrownBy(() -> transactionManager.get(get)) // 调用get方法，验证抛出异常
        .isInstanceOf(CrudException.class) // 断言抛出CrudException异常
        .hasMessageContaining("error") // 断言异常消息包含"error"
        .hasCause(exception); // 断言异常原因是原始的ExecutionException
  }

  @Test
  public void scan_ShouldReturnResults() throws ExecutionException, TransactionException { // 测试scan操作应该返回正确的结果列表，验证事务管理器将Scan操作转换为存储层的Scan调用
    // Arrange // 准备阶段
    Scan scan = // 创建Scan操作对象，指定命名空间、表名和分区键
        Scan.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("id", 0)).build();
    Scan scanWithLinearizableConsistency = // 创建具有线性一致性级别的Scan操作
        Scan.newBuilder(scan).consistency(Consistency.LINEARIZABLE).build();

    List<Result> results = Arrays.asList(mock(Result.class), mock(Result.class)); // 创建模拟结果列表
    Scanner scanner = mock(Scanner.class); // 模拟扫描器对象
    when(scanner.all()).thenReturn(results); // 设置Mock行为，当调用scanner.all()时返回结果列表
    when(storage.scan(scanWithLinearizableConsistency)).thenReturn(scanner); // 设置Mock行为，当调用存储层scan时返回扫描器

    // Act // 执行阶段
    List<Result> actual = transactionManager.scan(scan); // 调用事务管理器的scan方法

    // Assert // 断言阶段
    verify(storage).scan(scanWithLinearizableConsistency); // 验证存储层的scan方法被调用
    assertThat(actual).isEqualTo(results); // 断言返回的结果列表与预期一致
  }

  @Test
  public void scan_ExecutionExceptionThrownByStorage_ShouldThrowCrudException() // 测试当存储层抛出ExecutionException时，scan操作应该抛出CrudException
      throws ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Scan scan = // 创建Scan操作对象
        Scan.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("id", 0)).build();
    Scan scanWithLinearizableConsistency = // 创建具有线性一致性级别的Scan操作
        Scan.newBuilder(scan).consistency(Consistency.LINEARIZABLE).build();

    ExecutionException exception = new ExecutionException("error"); // 创建执行异常对象
    when(storage.scan(scanWithLinearizableConsistency)).thenThrow(exception); // 设置Mock行为，当调用存储层scan时抛出异常

    // Act Assert // 执行并断言
    assertThatThrownBy(() -> transactionManager.scan(scan)) // 调用scan方法，验证抛出异常
        .isInstanceOf(CrudException.class) // 断言抛出CrudException异常
        .hasMessageContaining("error") // 断言异常消息包含"error"
        .hasCause(exception); // 断言异常原因是原始的ExecutionException
  }

  @Test
  public void getScannerAndScannerOne_ShouldReturnScannerAndShouldReturnProperResult() // 测试getScanner和Scanner.one()方法应该返回正确的扫描器和单个结果
      throws ExecutionException, TransactionException, IOException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Scan scan = // 创建Scan操作对象
        Scan.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("id", 0)).build();

    Result result1 = mock(Result.class); // 创建第一个模拟结果
    Result result2 = mock(Result.class); // 创建第二个模拟结果
    Result result3 = mock(Result.class); // 创建第三个模拟结果

    Scanner scanner = mock(Scanner.class); // 模拟扫描器对象
    when(scanner.one()) // 设置scanner.one()的Mock行为，依次返回三个结果，最后返回空
        .thenReturn(Optional.of(result1)) // 第一次调用返回result1
        .thenReturn(Optional.of(result2)) // 第二次调用返回result2
        .thenReturn(Optional.of(result3)) // 第三次调用返回result3
        .thenReturn(Optional.empty()); // 第四次调用返回空，表示没有更多结果

    when(storage.scan(scan)).thenReturn(scanner); // 设置Mock行为，当调用存储层scan时返回扫描器

    // Act Assert // 执行并断言
    TransactionManagerCrudOperable.Scanner actual = transactionManager.getScanner(scan); // 调用getScanner获取扫描器
    assertThat(actual.one()).hasValue(result1); // 验证第一次调用one()返回result1
    assertThat(actual.one()).hasValue(result2); // 验证第二次调用one()返回result2
    assertThat(actual.one()).hasValue(result3); // 验证第三次调用one()返回result3
    assertThat(actual.one()).isEmpty(); // 验证第四次调用one()返回空
    actual.close(); // 关闭扫描器

    verify(storage).scan(scan); // 验证存储层的scan方法被调用
    verify(scanner).close(); // 验证扫描器的close方法被调用
  }

  @Test
  public void getScannerAndScannerAll_ShouldReturnScannerAndShouldReturnProperResults() // 测试getScanner和Scanner.all()方法应该返回正确的扫描器和所有结果列表
      throws ExecutionException, TransactionException, IOException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Scan scan = // 创建Scan操作对象
        Scan.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("id", 0)).build();

    Result result1 = mock(Result.class); // 创建第一个模拟结果
    Result result2 = mock(Result.class); // 创建第二个模拟结果
    Result result3 = mock(Result.class); // 创建第三个模拟结果

    Scanner scanner = mock(Scanner.class); // 模拟扫描器对象
    when(scanner.all()).thenReturn(Arrays.asList(result1, result2, result3)); // 设置Mock行为，当调用scanner.all()时返回所有结果

    when(storage.scan(scan)).thenReturn(scanner); // 设置Mock行为，当调用存储层scan时返回扫描器

    // Act Assert // 执行并断言
    TransactionManagerCrudOperable.Scanner actual = transactionManager.getScanner(scan); // 调用getScanner获取扫描器
    assertThat(actual.all()).containsExactly(result1, result2, result3); // 验证all()返回所有结果且顺序正确
    actual.close(); // 关闭扫描器

    verify(storage).scan(scan); // 验证存储层的scan方法被调用
    verify(scanner).close(); // 验证扫描器的close方法被调用
  }

  @Test
  public void getScannerAndScannerIterator_ShouldReturnScannerAndShouldReturnProperResults() // 测试getScanner和Scanner.iterator()方法应该返回正确的扫描器和迭代器遍历结果
      throws ExecutionException, TransactionException, IOException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Scan scan = // 创建Scan操作对象
        Scan.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("id", 0)).build();

    Result result1 = mock(Result.class); // 创建第一个模拟结果
    Result result2 = mock(Result.class); // 创建第二个模拟结果
    Result result3 = mock(Result.class); // 创建第三个模拟结果

    Scanner scanner = mock(Scanner.class); // 模拟扫描器对象
    when(scanner.one()) // 设置scanner.one()的Mock行为，依次返回三个结果，最后返回空
        .thenReturn(Optional.of(result1)) // 第一次调用返回result1
        .thenReturn(Optional.of(result2)) // 第二次调用返回result2
        .thenReturn(Optional.of(result3)) // 第三次调用返回result3
        .thenReturn(Optional.empty()); // 第四次调用返回空，表示没有更多结果

    when(storage.scan(scan)).thenReturn(scanner); // 设置Mock行为，当调用存储层scan时返回扫描器

    // Act Assert // 执行并断言
    TransactionManagerCrudOperable.Scanner actual = transactionManager.getScanner(scan); // 调用getScanner获取扫描器

    Iterator<Result> iterator = actual.iterator(); // 获取迭代器
    assertThat(iterator.hasNext()).isTrue(); // 验证迭代器有下一个元素
    assertThat(iterator.next()).isEqualTo(result1); // 验证第一个元素是result1
    assertThat(iterator.hasNext()).isTrue(); // 验证迭代器还有下一个元素
    assertThat(iterator.next()).isEqualTo(result2); // 验证第二个元素是result2
    assertThat(iterator.hasNext()).isTrue(); // 验证迭代器还有下一个元素
    assertThat(iterator.next()).isEqualTo(result3); // 验证第三个元素是result3
    assertThat(iterator.hasNext()).isFalse(); // 验证迭代器没有更多元素
    actual.close(); // 关闭扫描器

    verify(storage).scan(scan); // 验证存储层的scan方法被调用
    verify(scanner).close(); // 验证扫描器的close方法被调用
  }

  @Test
  public void getScanner_WhenExecutionExceptionThrownByJdbcService_ShouldThrowCrudException() // 测试当JDBC服务抛出ExecutionException时，getScanner应该抛出CrudException
      throws ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Scan scan = // 创建Scan操作对象
        Scan.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("id", 0)).build();

    ExecutionException executionException = mock(ExecutionException.class); // 模拟执行异常对象
    when(executionException.getMessage()).thenReturn("error"); // 设置异常消息
    when(storage.scan(scan)).thenThrow(executionException); // 设置Mock行为，当调用存储层scan时抛出异常

    // Act Assert // 执行并断言
    assertThatThrownBy(() -> transactionManager.getScanner(scan)).isInstanceOf(CrudException.class); // 调用getScanner方法，验证抛出CrudException
  }

  @Test
  public void
      getScannerAndScannerOne_WhenExecutionExceptionThrownByScannerOne_ShouldThrowCrudException() // 测试当scanner.one()抛出ExecutionException时，应该抛出CrudException
          throws ExecutionException, CrudException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Scan scan = // 创建Scan操作对象
        Scan.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("id", 0)).build();

    Scanner scanner = mock(Scanner.class); // 模拟扫描器对象

    ExecutionException executionException = mock(ExecutionException.class); // 模拟执行异常对象
    when(executionException.getMessage()).thenReturn("error"); // 设置异常消息
    when(scanner.one()).thenThrow(executionException); // 设置Mock行为，当调用scanner.one()时抛出异常

    when(storage.scan(scan)).thenReturn(scanner); // 设置Mock行为，当调用存储层scan时返回扫描器

    // Act Assert // 执行并断言
    TransactionManagerCrudOperable.Scanner actual = transactionManager.getScanner(scan); // 调用getScanner获取扫描器
    assertThatThrownBy(actual::one).isInstanceOf(CrudException.class); // 调用one()方法，验证抛出CrudException
  }

  @Test
  public void
      getScannerAndScannerAll_WhenExecutionExceptionThrownByScannerAll_ShouldThrowCrudException() // 测试当scanner.all()抛出ExecutionException时，应该抛出CrudException
          throws ExecutionException, CrudException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Scan scan = // 创建Scan操作对象
        Scan.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("id", 0)).build();

    Scanner scanner = mock(Scanner.class); // 模拟扫描器对象

    ExecutionException executionException = mock(ExecutionException.class); // 模拟执行异常对象
    when(executionException.getMessage()).thenReturn("error"); // 设置异常消息
    when(scanner.all()).thenThrow(executionException); // 设置Mock行为，当调用scanner.all()时抛出异常

    when(storage.scan(scan)).thenReturn(scanner); // 设置Mock行为，当调用存储层scan时返回扫描器

    // Act Assert // 执行并断言
    TransactionManagerCrudOperable.Scanner actual = transactionManager.getScanner(scan); // 调用getScanner获取扫描器
    assertThatThrownBy(actual::all).isInstanceOf(CrudException.class); // 调用all()方法，验证抛出CrudException
  }

  @Test
  public void
      getScannerAndScannerClose_WhenIOExceptionThrownByScannerClose_ShouldThrowCrudException() // 测试当scanner.close()抛出IOException时，应该抛出CrudException
          throws ExecutionException, CrudException, IOException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Scan scan = // 创建Scan操作对象
        Scan.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("id", 0)).build();

    Scanner scanner = mock(Scanner.class); // 模拟扫描器对象

    IOException ioException = mock(IOException.class); // 模拟IO异常对象
    when(ioException.getMessage()).thenReturn("error"); // 设置异常消息
    doThrow(ioException).when(scanner).close(); // 设置Mock行为，当调用scanner.close()时抛出异常

    when(storage.scan(scan)).thenReturn(scanner); // 设置Mock行为，当调用存储层scan时返回扫描器

    // Act Assert // 执行并断言
    TransactionManagerCrudOperable.Scanner actual = transactionManager.getScanner(scan); // 调用getScanner获取扫描器
    assertThatThrownBy(actual::close).isInstanceOf(CrudException.class); // 调用close()方法，验证抛出CrudException
  }

  @Test
  public void put_ShouldCallStorageProperly() throws ExecutionException, TransactionException { // 测试put操作应该正确调用存储层，验证事务管理器将Put操作转换为存储层的Put调用
    // Arrange // 准备阶段
    Put put = // 创建Put操作对象，指定命名空间、表名、分区键和列值
        Put.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("id", 0))
            .intValue("col", 0)
            .build();
    Put putWithLinearizableConsistency = // 创建具有线性一致性级别的Put操作
        Put.newBuilder(put).consistency(Consistency.LINEARIZABLE).build();

    // Act // 执行阶段
    transactionManager.put(put); // 调用事务管理器的put方法

    // Verify // 验证阶段
    verify(storage).put(putWithLinearizableConsistency); // 验证存储层的put方法被调用，且参数正确
  }

  @Test
  public void put_ExecutionExceptionThrownByStorage_ShouldThrowCrudException() // 测试当存储层抛出ExecutionException时，put操作应该抛出CrudException
      throws ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Put put = // 创建Put操作对象
        Put.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("id", 0))
            .intValue("col", 0)
            .build();
    Put putWithLinearizableConsistency = // 创建具有线性一致性级别的Put操作
        Put.newBuilder(put).consistency(Consistency.LINEARIZABLE).build();

    ExecutionException exception = new ExecutionException("error"); // 创建执行异常对象
    doThrow(exception).when(storage).put(putWithLinearizableConsistency); // 设置Mock行为，当调用存储层put时抛出异常

    // Act Assert // 执行并断言
    assertThatThrownBy(() -> transactionManager.put(put)) // 调用put方法，验证抛出异常
        .isInstanceOf(CrudException.class) // 断言抛出CrudException异常
        .hasMessageContaining("error") // 断言异常消息包含"error"
        .hasCause(exception); // 断言异常原因是原始的ExecutionException
  }

  @Test
  public void
      put_WithCondition_NoMutationExceptionThrownByStorage_ShouldThrowUnsatisfiedConditionException() // 测试当带条件的Put操作导致存储层抛出NoMutationException时，应该抛出UnsatisfiedConditionException
          throws ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Put put = // 创建带条件的Put操作对象，条件为不存在时插入
        Put.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("id", 0))
            .intValue("col", 0)
            .condition(ConditionBuilder.putIfNotExists())
            .build();
    Put putWithLinearizableConsistency = // 创建具有线性一致性级别的Put操作
        Put.newBuilder(put).consistency(Consistency.LINEARIZABLE).build();

    doThrow(NoMutationException.class).when(storage).put(putWithLinearizableConsistency); // 设置Mock行为，当调用存储层put时抛出NoMutationException

    // Act Assert // 执行并断言
    assertThatThrownBy(() -> transactionManager.put(put)) // 调用put方法，验证抛出异常
        .isInstanceOf(UnsatisfiedConditionException.class); // 断言抛出UnsatisfiedConditionException异常，表示条件未满足
  }

  @Test
  public void insert_ShouldCallStorageProperly() throws ExecutionException, TransactionException { // 测试insert操作应该正确调用存储层，验证事务管理器将Insert操作转换为带putIfNotExists条件的Put调用
    // Arrange // 准备阶段
    Insert insert = // 创建Insert操作对象
        Insert.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("id", 0))
            .intValue("col", 0)
            .build();

    // Act // 执行阶段
    transactionManager.insert(insert); // 调用事务管理器的insert方法

    // Verify // 验证阶段
    verify(storage) // 验证存储层的put方法被调用
        .put(
            Put.newBuilder() // 预期的Put操作，包含putIfNotExists条件
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt("id", 0))
                .intValue("col", 0)
                .condition(ConditionBuilder.putIfNotExists()) // 添加不存在时插入的条件
                .consistency(Consistency.LINEARIZABLE) // 设置线性一致性级别
                .build());
  }

  @Test
  public void insert_ExecutionExceptionThrownByStorage_ShouldThrowCrudException() // 测试当存储层抛出ExecutionException时，insert操作应该抛出CrudException
      throws ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Insert insert = // 创建Insert操作对象
        Insert.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("id", 0))
            .intValue("col", 0)
            .build();

    ExecutionException exception = new ExecutionException("error"); // 创建执行异常对象
    doThrow(exception) // 设置Mock行为，当调用存储层put时抛出异常
        .when(storage)
        .put(
            Put.newBuilder() // 预期的Put操作
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt("id", 0))
                .intValue("col", 0)
                .condition(ConditionBuilder.putIfNotExists()) // 带putIfNotExists条件
                .consistency(Consistency.LINEARIZABLE) // 线性一致性级别
                .build());

    // Act Assert // 执行并断言
    assertThatThrownBy(() -> transactionManager.insert(insert)) // 调用insert方法，验证抛出异常
        .isInstanceOf(CrudException.class) // 断言抛出CrudException异常
        .hasMessageContaining("error") // 断言异常消息包含"error"
        .hasCause(exception); // 断言异常原因是原始的ExecutionException
  }

  @Test
  public void insert_NoMutationExceptionThrownByStorage_ShouldThrowCrudConflictException() // 测试当存储层抛出NoMutationException时，insert操作应该抛出CrudConflictException，表示插入冲突
      throws ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Insert insert = // 创建Insert操作对象
        Insert.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("id", 0))
            .intValue("col", 0)
            .build();

    doThrow(NoMutationException.class) // 设置Mock行为，当调用存储层put时抛出NoMutationException
        .when(storage)
        .put(
            Put.newBuilder() // 预期的Put操作
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt("id", 0))
                .intValue("col", 0)
                .condition(ConditionBuilder.putIfNotExists()) // 带putIfNotExists条件
                .consistency(Consistency.LINEARIZABLE) // 线性一致性级别
                .build());

    // Act Assert // 执行并断言
    assertThatThrownBy(() -> transactionManager.insert(insert)) // 调用insert方法，验证抛出异常
        .isInstanceOf(CrudConflictException.class); // 断言抛出CrudConflictException异常，表示记录已存在
  }

  @Test
  public void upsert_ShouldCallStorageProperly() throws ExecutionException, TransactionException { // 测试upsert操作应该正确调用存储层，验证事务管理器将Upsert操作转换为不带条件的Put调用
    // Arrange // 准备阶段
    Upsert upsert = // 创建Upsert操作对象
        Upsert.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("id", 0))
            .intValue("col", 0)
            .build();

    // Act // 执行阶段
    transactionManager.upsert(upsert); // 调用事务管理器的upsert方法

    // Verify // 验证阶段
    verify(storage) // 验证存储层的put方法被调用
        .put(
            Put.newBuilder() // 预期的Put操作，不带任何条件
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt("id", 0))
                .intValue("col", 0)
                .consistency(Consistency.LINEARIZABLE) // 设置线性一致性级别
                .build());
  }

  @Test
  public void upsert_ExecutionExceptionThrownByStorage_ShouldThrowCrudException() // 测试当存储层抛出ExecutionException时，upsert操作应该抛出CrudException
      throws ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Upsert upsert = // 创建Upsert操作对象
        Upsert.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("id", 0))
            .intValue("col", 0)
            .build();

    ExecutionException exception = new ExecutionException("error"); // 创建执行异常对象
    doThrow(exception) // 设置Mock行为，当调用存储层put时抛出异常
        .when(storage)
        .put(
            Put.newBuilder() // 预期的Put操作
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt("id", 0))
                .intValue("col", 0)
                .consistency(Consistency.LINEARIZABLE) // 线性一致性级别
                .build());

    // Act Assert // 执行并断言
    assertThatThrownBy(() -> transactionManager.upsert(upsert)) // 调用upsert方法，验证抛出异常
        .isInstanceOf(CrudException.class) // 断言抛出CrudException异常
        .hasMessageContaining("error") // 断言异常消息包含"error"
        .hasCause(exception); // 断言异常原因是原始的ExecutionException
  }

  @Test
  public void update_WithoutCondition_ShouldCallStorageProperly() // 测试不带条件的update操作应该正确调用存储层，验证事务管理器将Update操作转换为带putIfExists条件的Put调用
      throws ExecutionException, TransactionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Update update = // 创建Update操作对象
        Update.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("id", 0))
            .intValue("col", 0)
            .build();

    // Act // 执行阶段
    transactionManager.update(update); // 调用事务管理器的update方法

    // Verify // 验证阶段
    verify(storage) // 验证存储层的put方法被调用
        .put(
            Put.newBuilder() // 预期的Put操作，包含putIfExists条件
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt("id", 0))
                .intValue("col", 0)
                .condition(ConditionBuilder.putIfExists()) // 添加存在时更新的条件
                .consistency(Consistency.LINEARIZABLE) // 设置线性一致性级别
                .build());
  }

  @Test
  public void update_WithCondition_ShouldCallStorageProperly() // 测试带条件的update操作应该正确调用存储层，验证事务管理器将Update操作转换为带自定义条件的Put调用
      throws ExecutionException, TransactionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Update update = // 创建带条件的Update操作对象
        Update.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("id", 0))
            .intValue("col", 0)
            .condition(
                ConditionBuilder.updateIf(ConditionBuilder.column("col").isEqualToInt(1)).build()) // 添加条件：col列等于1时更新
            .build();

    // Act // 执行阶段
    transactionManager.update(update); // 调用事务管理器的update方法

    // Verify // 验证阶段
    verify(storage) // 验证存储层的put方法被调用
        .put(
            Put.newBuilder() // 预期的Put操作，包含转换后的条件
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt("id", 0))
                .intValue("col", 0)
                .condition(
                    ConditionBuilder.putIf(ConditionBuilder.column("col").isEqualToInt(1)).build()) // 将updateIf条件转换为putIf条件
                .consistency(Consistency.LINEARIZABLE) // 设置线性一致性级别
                .build());
  }

  @Test
  public void update_ExecutionExceptionThrownByStorage_ShouldThrowCrudException() // 测试当存储层抛出ExecutionException时，update操作应该抛出CrudException
      throws ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Update update = // 创建Update操作对象
        Update.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("id", 0))
            .intValue("col", 0)
            .build();

    ExecutionException exception = new ExecutionException("error"); // 创建执行异常对象
    doThrow(exception) // 设置Mock行为，当调用存储层put时抛出异常
        .when(storage)
        .put(
            Put.newBuilder() // 预期的Put操作
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt("id", 0))
                .intValue("col", 0)
                .condition(ConditionBuilder.putIfExists()) // 带putIfExists条件
                .consistency(Consistency.LINEARIZABLE) // 线性一致性级别
                .build());

    // Act Assert // 执行并断言
    assertThatThrownBy(() -> transactionManager.update(update)) // 调用update方法，验证抛出异常
        .isInstanceOf(CrudException.class) // 断言抛出CrudException异常
        .hasMessageContaining("error") // 断言异常消息包含"error"
        .hasCause(exception); // 断言异常原因是原始的ExecutionException
  }

  @Test
  public void update_WithoutCondition_NoMutationExceptionThrownByStorage_ShouldDoNothing() // 测试不带条件的update操作，当存储层抛出NoMutationException时应该什么都不做
      throws ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Update update = // 创建Update操作对象
        Update.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("id", 0))
            .intValue("col", 0)
            .build();

    doThrow(NoMutationException.class) // 设置Mock行为，当调用存储层put时抛出NoMutationException
        .when(storage)
        .put(
            Put.newBuilder() // 预期的Put操作
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt("id", 0))
                .intValue("col", 0)
                .condition(ConditionBuilder.putIfExists()) // 带putIfExists条件
                .consistency(Consistency.LINEARIZABLE) // 线性一致性级别
                .build());

    // Act Assert // 执行并断言
    assertThatCode(() -> transactionManager.update(update)).doesNotThrowAnyException(); // 验证调用update方法不抛出任何异常
  }

  @Test
  public void
      update_WithCondition_NoMutationExceptionThrownByStorage_ShouldThrowUnsatisfiedConditionException() // 测试带条件的update操作，当存储层抛出NoMutationException时应该抛出UnsatisfiedConditionException
          throws ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Update update = // 创建带条件的Update操作对象
        Update.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("id", 0))
            .intValue("col", 0)
            .condition(
                ConditionBuilder.updateIf(ConditionBuilder.column("col").isEqualToInt(1)).build()) // 添加条件
            .build();

    doThrow(NoMutationException.class) // 设置Mock行为，当调用存储层put时抛出NoMutationException
        .when(storage)
        .put(
            Put.newBuilder() // 预期的Put操作
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt("id", 0))
                .intValue("col", 0)
                .condition(
                    ConditionBuilder.putIf(ConditionBuilder.column("col").isEqualToInt(1)).build()) // 转换后的条件
                .consistency(Consistency.LINEARIZABLE) // 线性一致性级别
                .build());

    // Act Assert // 执行并断言
    assertThatThrownBy(() -> transactionManager.update(update)) // 调用update方法，验证抛出异常
        .isInstanceOf(UnsatisfiedConditionException.class); // 断言抛出UnsatisfiedConditionException异常
  }

  @Test
  public void delete_ShouldCallStorageProperly() throws ExecutionException, TransactionException { // 测试delete操作应该正确调用存储层，验证事务管理器将Delete操作转换为存储层的Delete调用
    // Arrange // 准备阶段
    Delete delete = // 创建Delete操作对象，指定命名空间、表名和分区键
        Delete.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("id", 0)).build();
    Delete deleteWithLinearizableConsistency = // 创建具有线性一致性级别的Delete操作
        Delete.newBuilder(delete).consistency(Consistency.LINEARIZABLE).build();

    // Act // 执行阶段
    transactionManager.delete(delete); // 调用事务管理器的delete方法

    // Verify // 验证阶段
    verify(storage).delete(deleteWithLinearizableConsistency); // 验证存储层的delete方法被调用，且参数正确
  }

  @Test
  public void delete_ExecutionExceptionThrownByStorage_ShouldThrowCrudException() // 测试当存储层抛出ExecutionException时，delete操作应该抛出CrudException
      throws ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Delete delete = // 创建Delete操作对象
        Delete.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("id", 0)).build();
    Delete deleteWithLinearizableConsistency = // 创建具有线性一致性级别的Delete操作
        Delete.newBuilder(delete).consistency(Consistency.LINEARIZABLE).build();

    ExecutionException exception = new ExecutionException("error"); // 创建执行异常对象
    doThrow(exception).when(storage).delete(deleteWithLinearizableConsistency); // 设置Mock行为，当调用存储层delete时抛出异常

    // Act Assert // 执行并断言
    assertThatThrownBy(() -> transactionManager.delete(delete)) // 调用delete方法，验证抛出异常
        .isInstanceOf(CrudException.class) // 断言抛出CrudException异常
        .hasMessageContaining("error") // 断言异常消息包含"error"
        .hasCause(exception); // 断言异常原因是原始的ExecutionException
  }

  @Test
  public void
      delete_WithCondition_NoMutationExceptionThrownByStorage_ShouldThrowUnsatisfiedConditionException() // 测试当带条件的Delete操作导致存储层抛出NoMutationException时，应该抛出UnsatisfiedConditionException
          throws ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Delete delete = // 创建带条件的Delete操作对象，条件为存在时删除
        Delete.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("id", 0))
            .condition(ConditionBuilder.deleteIfExists())
            .build();
    Delete deleteWithLinearizableConsistency = // 创建具有线性一致性级别的Delete操作
        Delete.newBuilder(delete).consistency(Consistency.LINEARIZABLE).build();

    doThrow(NoMutationException.class).when(storage).delete(deleteWithLinearizableConsistency); // 设置Mock行为，当调用存储层delete时抛出NoMutationException

    // Act Assert // 执行并断言
    assertThatThrownBy(() -> transactionManager.delete(delete)) // 调用delete方法，验证抛出异常
        .isInstanceOf(UnsatisfiedConditionException.class); // 断言抛出UnsatisfiedConditionException异常，表示条件未满足
  }

  @Test
  public void mutate_WithPut_ShouldCallStorageProperly() throws Exception { // 测试mutate操作包含Put时应该正确调用存储层
    // Arrange // 准备阶段
    Put put = // 创建Put操作对象
        Put.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("id", 0))
            .intValue("col", 0)
            .build();
    Put putWithLinearizableConsistency = // 创建具有线性一致性级别的Put操作
        Put.newBuilder(put).consistency(Consistency.LINEARIZABLE).build();

    // Act // 执行阶段
    transactionManager.mutate(Collections.singletonList(put)); // 调用mutate方法，传入包含Put的列表

    // Assert // 断言阶段
    verify(storage).put(putWithLinearizableConsistency); // 验证存储层的put方法被调用
  }

  @Test
  public void mutate_WithInsert_ShouldCallStorageProperly() throws Exception { // 测试mutate操作包含Insert时应该正确调用存储层
    // Arrange // 准备阶段
    Insert insert = // 创建Insert操作对象
        Insert.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("id", 0))
            .intValue("col", 0)
            .build();

    // Act // 执行阶段
    transactionManager.mutate(Collections.singletonList(insert)); // 调用mutate方法，传入包含Insert的列表

    // Assert // 断言阶段
    verify(storage) // 验证存储层的put方法被调用
        .put(
            Put.newBuilder() // 预期的Put操作
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt("id", 0))
                .intValue("col", 0)
                .condition(ConditionBuilder.putIfNotExists()) // 带putIfNotExists条件
                .consistency(Consistency.LINEARIZABLE) // 线性一致性级别
                .build());
  }

  @Test
  public void mutate_WithUpsert_ShouldCallStorageProperly() throws Exception { // 测试mutate操作包含Upsert时应该正确调用存储层
    // Arrange // 准备阶段
    Upsert upsert = // 创建Upsert操作对象
        Upsert.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("id", 0))
            .intValue("col", 0)
            .build();

    // Act // 执行阶段
    transactionManager.mutate(Collections.singletonList(upsert)); // 调用mutate方法，传入包含Upsert的列表

    // Assert // 断言阶段
    verify(storage) // 验证存储层的put方法被调用
        .put(
            Put.newBuilder() // 预期的Put操作
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt("id", 0))
                .intValue("col", 0)
                .consistency(Consistency.LINEARIZABLE) // 线性一致性级别
                .build());
  }

  @Test
  public void mutate_WithUpdate_ShouldCallStorageProperly() throws Exception { // 测试mutate操作包含Update时应该正确调用存储层
    // Arrange // 准备阶段
    Update update = // 创建Update操作对象
        Update.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("id", 0))
            .intValue("col", 0)
            .build();

    // Act // 执行阶段
    transactionManager.mutate(Collections.singletonList(update)); // 调用mutate方法，传入包含Update的列表

    // Assert // 断言阶段
    verify(storage) // 验证存储层的put方法被调用
        .put(
            Put.newBuilder() // 预期的Put操作
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt("id", 0))
                .intValue("col", 0)
                .condition(ConditionBuilder.putIfExists()) // 带putIfExists条件
                .consistency(Consistency.LINEARIZABLE) // 线性一致性级别
                .build());
  }

  @Test
  public void mutate_WithDelete_ShouldCallStorageProperly() throws Exception { // 测试mutate操作包含Delete时应该正确调用存储层
    // Arrange // 准备阶段
    Delete delete = // 创建Delete操作对象
        Delete.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("id", 0)).build();
    Delete deleteWithLinearizableConsistency = // 创建具有线性一致性级别的Delete操作
        Delete.newBuilder(delete).consistency(Consistency.LINEARIZABLE).build();

    // Act // 执行阶段
    transactionManager.mutate(Collections.singletonList(delete)); // 调用mutate方法，传入包含Delete的列表

    // Assert // 断言阶段
    verify(storage).delete(deleteWithLinearizableConsistency); // 验证存储层的delete方法被调用
  }

  @Test
  public void mutate_EmptyMutations_ShouldThrowIllegalArgumentException() { // 测试mutate操作传入空的变更列表时应该抛出IllegalArgumentException
    // Arrange // 准备阶段，无需额外准备

    // Act Assert // 执行并断言
    assertThatThrownBy(() -> transactionManager.mutate(Collections.emptyList())) // 调用mutate方法，传入空列表
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
  }

  @Test
  public void mutate_MultipleMutations_ShouldThrowUnsupportedOperationException() { // 测试mutate操作传入多个变更时应该抛出UnsupportedOperationException，因为单次CRUD操作不支持批量变更
    // Arrange // 准备阶段
    Put put1 = // 创建第一个Put操作对象
        Put.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("id", 0))
            .intValue("col", 0)
            .build();
    Put put2 = // 创建第二个Put操作对象
        Put.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("id", 1))
            .intValue("col", 1)
            .build();

    // Act Assert // 执行并断言
    assertThatThrownBy(() -> transactionManager.mutate(Arrays.asList(put1, put2))) // 调用mutate方法，传入两个Put操作
        .isInstanceOf(UnsupportedOperationException.class); // 断言抛出UnsupportedOperationException异常
  }

  @Test
  public void batch_WithGetOperation_ShouldReturnBatchResult() throws Exception { // 测试batch操作包含Get时应该返回正确的批量结果
    // Arrange // 准备阶段
    Get get = // 创建Get操作对象
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("id", 0)).build();
    Get getWithLinearizableConsistency = // 创建具有线性一致性级别的Get操作
        Get.newBuilder(get).consistency(Consistency.LINEARIZABLE).build();

    Result result = mock(Result.class); // 模拟查询结果对象
    when(storage.get(getWithLinearizableConsistency)).thenReturn(Optional.of(result)); // 设置Mock行为，当调用存储层get时返回结果

    // Act // 执行阶段
    List<CrudOperable.BatchResult> batchResults = // 调用batch方法，传入包含Get的列表
        transactionManager.batch(Collections.singletonList(get));

    // Assert // 断言阶段
    verify(storage).get(getWithLinearizableConsistency); // 验证存储层的get方法被调用
    assertThat(batchResults).hasSize(1); // 断言批量结果列表大小为1
    assertThat(batchResults.get(0).getType()).isEqualTo(CrudOperable.BatchResult.Type.GET); // 断言批量结果类型为GET
    assertThat(batchResults.get(0).getGetResult()).isEqualTo(Optional.of(result)); // 断言批量结果的Get结果与预期一致
  }

  @Test
  public void batch_WithScanOperation_ShouldReturnBatchResult() throws Exception { // 测试batch操作包含Scan时应该返回正确的批量结果
    // Arrange // 准备阶段
    Scan scan = // 创建Scan操作对象
        Scan.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("id", 0)).build();
    Scan scanWithLinearizableConsistency = // 创建具有线性一致性级别的Scan操作
        Scan.newBuilder(scan).consistency(Consistency.LINEARIZABLE).build();

    List<Result> results = Arrays.asList(mock(Result.class), mock(Result.class)); // 创建模拟结果列表
    Scanner scanner = mock(Scanner.class); // 模拟扫描器对象
    when(scanner.all()).thenReturn(results); // 设置Mock行为，当调用scanner.all()时返回结果列表
    when(storage.scan(scanWithLinearizableConsistency)).thenReturn(scanner); // 设置Mock行为，当调用存储层scan时返回扫描器

    // Act // 执行阶段
    List<CrudOperable.BatchResult> batchResults = // 调用batch方法，传入包含Scan的列表
        transactionManager.batch(Collections.singletonList(scan));

    // Assert // 断言阶段
    verify(storage).scan(scanWithLinearizableConsistency); // 验证存储层的scan方法被调用
    assertThat(batchResults).hasSize(1); // 断言批量结果列表大小为1
    assertThat(batchResults.get(0).getType()).isEqualTo(CrudOperable.BatchResult.Type.SCAN); // 断言批量结果类型为SCAN
    assertThat(batchResults.get(0).getScanResult()).isEqualTo(results); // 断言批量结果的Scan结果与预期一致
  }

  @Test
  public void batch_WithPutOperation_ShouldReturnEmptyBatchResult() throws Exception { // 测试batch操作包含Put时应该返回空的批量结果
    // Arrange // 准备阶段
    Put put = // 创建Put操作对象
        Put.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("id", 0))
            .intValue("col", 0)
            .build();
    Put putWithLinearizableConsistency = // 创建具有线性一致性级别的Put操作
        Put.newBuilder(put).consistency(Consistency.LINEARIZABLE).build();

    // Act // 执行阶段
    List<CrudOperable.BatchResult> batchResults = // 调用batch方法，传入包含Put的列表
        transactionManager.batch(Collections.singletonList(put));

    // Assert // 断言阶段
    verify(storage).put(putWithLinearizableConsistency); // 验证存储层的put方法被调用
    assertThat(batchResults).hasSize(1); // 断言批量结果列表大小为1
    assertThat(batchResults.get(0).getType()).isEqualTo(CrudOperable.BatchResult.Type.PUT); // 断言批量结果类型为PUT
    // Empty batch result should throw IllegalStateException when accessing results // 空的批量结果在访问结果时应该抛出IllegalStateException
    assertThatThrownBy(() -> batchResults.get(0).getGetResult()) // 尝试获取Get结果
        .isInstanceOf(IllegalStateException.class); // 断言抛出IllegalStateException异常
    assertThatThrownBy(() -> batchResults.get(0).getScanResult()) // 尝试获取Scan结果
        .isInstanceOf(IllegalStateException.class); // 断言抛出IllegalStateException异常
  }

  @Test
  public void batch_WithInsertOperation_ShouldReturnEmptyBatchResult() throws Exception { // 测试batch操作包含Insert时应该返回空的批量结果
    // Arrange // 准备阶段
    Insert insert = // 创建Insert操作对象
        Insert.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("id", 0))
            .intValue("col", 0)
            .build();

    // Act // 执行阶段
    List<CrudOperable.BatchResult> batchResults = // 调用batch方法，传入包含Insert的列表
        transactionManager.batch(Collections.singletonList(insert));

    // Assert // 断言阶段
    verify(storage) // 验证存储层的put方法被调用
        .put(
            Put.newBuilder() // 预期的Put操作
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt("id", 0))
                .intValue("col", 0)
                .condition(ConditionBuilder.putIfNotExists()) // 带putIfNotExists条件
                .consistency(Consistency.LINEARIZABLE) // 线性一致性级别
                .build());
    assertThat(batchResults).hasSize(1); // 断言批量结果列表大小为1
    assertThat(batchResults.get(0).getType()).isEqualTo(CrudOperable.BatchResult.Type.INSERT); // 断言批量结果类型为INSERT
    assertThatThrownBy(() -> batchResults.get(0).getGetResult()) // 尝试获取Get结果
        .isInstanceOf(IllegalStateException.class); // 断言抛出IllegalStateException异常
    assertThatThrownBy(() -> batchResults.get(0).getScanResult()) // 尝试获取Scan结果
        .isInstanceOf(IllegalStateException.class); // 断言抛出IllegalStateException异常
  }

  @Test
  public void batch_WithUpsertOperation_ShouldReturnEmptyBatchResult() throws Exception { // 测试batch操作包含Upsert时应该返回空的批量结果
    // Arrange // 准备阶段
    Upsert upsert = // 创建Upsert操作对象
        Upsert.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("id", 0))
            .intValue("col", 0)
            .build();

    // Act // 执行阶段
    List<CrudOperable.BatchResult> batchResults = // 调用batch方法，传入包含Upsert的列表
        transactionManager.batch(Collections.singletonList(upsert));

    // Assert // 断言阶段
    verify(storage) // 验证存储层的put方法被调用
        .put(
            Put.newBuilder() // 预期的Put操作
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt("id", 0))
                .intValue("col", 0)
                .consistency(Consistency.LINEARIZABLE) // 线性一致性级别
                .build());
    assertThat(batchResults).hasSize(1); // 断言批量结果列表大小为1
    assertThat(batchResults.get(0).getType()).isEqualTo(CrudOperable.BatchResult.Type.UPSERT); // 断言批量结果类型为UPSERT
    assertThatThrownBy(() -> batchResults.get(0).getGetResult()) // 尝试获取Get结果
        .isInstanceOf(IllegalStateException.class); // 断言抛出IllegalStateException异常
    assertThatThrownBy(() -> batchResults.get(0).getScanResult()) // 尝试获取Scan结果
        .isInstanceOf(IllegalStateException.class); // 断言抛出IllegalStateException异常
  }

  @Test
  public void batch_WithUpdateOperation_ShouldReturnEmptyBatchResult() throws Exception { // 测试batch操作包含Update时应该返回空的批量结果
    // Arrange // 准备阶段
    Update update = // 创建Update操作对象
        Update.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("id", 0))
            .intValue("col", 0)
            .build();

    // Act // 执行阶段
    List<CrudOperable.BatchResult> batchResults = // 调用batch方法，传入包含Update的列表
        transactionManager.batch(Collections.singletonList(update));

    // Assert // 断言阶段
    verify(storage) // 验证存储层的put方法被调用
        .put(
            Put.newBuilder() // 预期的Put操作
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt("id", 0))
                .intValue("col", 0)
                .condition(ConditionBuilder.putIfExists()) // 带putIfExists条件
                .consistency(Consistency.LINEARIZABLE) // 线性一致性级别
                .build());
    assertThat(batchResults).hasSize(1); // 断言批量结果列表大小为1
    assertThat(batchResults.get(0).getType()).isEqualTo(CrudOperable.BatchResult.Type.UPDATE); // 断言批量结果类型为UPDATE
    assertThatThrownBy(() -> batchResults.get(0).getGetResult()) // 尝试获取Get结果
        .isInstanceOf(IllegalStateException.class); // 断言抛出IllegalStateException异常
    assertThatThrownBy(() -> batchResults.get(0).getScanResult()) // 尝试获取Scan结果
        .isInstanceOf(IllegalStateException.class); // 断言抛出IllegalStateException异常
  }

  @Test
  public void batch_WithDeleteOperation_ShouldReturnEmptyBatchResult() throws Exception { // 测试batch操作包含Delete时应该返回空的批量结果
    // Arrange // 准备阶段
    Delete delete = // 创建Delete操作对象
        Delete.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("id", 0)).build();
    Delete deleteWithLinearizableConsistency = // 创建具有线性一致性级别的Delete操作
        Delete.newBuilder(delete).consistency(Consistency.LINEARIZABLE).build();

    // Act // 执行阶段
    List<CrudOperable.BatchResult> batchResults = // 调用batch方法，传入包含Delete的列表
        transactionManager.batch(Collections.singletonList(delete));

    // Assert // 断言阶段
    verify(storage).delete(deleteWithLinearizableConsistency); // 验证存储层的delete方法被调用
    assertThat(batchResults).hasSize(1); // 断言批量结果列表大小为1
    assertThat(batchResults.get(0).getType()).isEqualTo(CrudOperable.BatchResult.Type.DELETE); // 断言批量结果类型为DELETE
    assertThatThrownBy(() -> batchResults.get(0).getGetResult()) // 尝试获取Get结果
        .isInstanceOf(IllegalStateException.class); // 断言抛出IllegalStateException异常
    assertThatThrownBy(() -> batchResults.get(0).getScanResult()) // 尝试获取Scan结果
        .isInstanceOf(IllegalStateException.class); // 断言抛出IllegalStateException异常
  }

  @Test
  public void batch_EmptyOperations_ShouldThrowIllegalArgumentException() { // 测试batch操作传入空的操作列表时应该抛出IllegalArgumentException
    // Arrange // 准备阶段，无需额外准备

    // Act Assert // 执行并断言
    assertThatThrownBy(() -> transactionManager.batch(Collections.emptyList())) // 调用batch方法，传入空列表
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常
  }

  @Test
  public void batch_MultipleOperations_ShouldThrowUnsupportedOperationException() { // 测试batch操作传入多个操作时应该抛出UnsupportedOperationException，因为单次CRUD操作不支持批量操作
    // Arrange // 准备阶段
    Get get1 = // 创建第一个Get操作对象
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("id", 0)).build();
    Get get2 = // 创建第二个Get操作对象
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("id", 1)).build();

    // Act Assert // 执行并断言
    assertThatThrownBy(() -> transactionManager.batch(Arrays.asList(get1, get2))) // 调用batch方法，传入两个Get操作
        .isInstanceOf(UnsupportedOperationException.class); // 断言抛出UnsupportedOperationException异常
  }
}