package com.scalar.db.storage.objectstorage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.scalar.db.api.ConditionBuilder;
import com.scalar.db.api.ConditionalExpression;
import com.scalar.db.api.Delete;
import com.scalar.db.api.Get;
import com.scalar.db.api.Put;
import com.scalar.db.api.Result;
import com.scalar.db.api.Scan;
import com.scalar.db.api.Scanner;
import com.scalar.db.common.FilterableScanner;
import com.scalar.db.common.checker.OperationChecker;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.Key;
import java.util.Arrays;
import java.util.Optional;
import java.util.Properties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class ObjectStorageTest { // ObjectStorage存储实现的单元测试类，验证Get、Scan、Put、Delete、Mutate等操作的正确性、条件处理逻辑、投影扩展机制以及操作检查器的异常传播
  private static final int ANY_LIMIT = 100; // 测试用的任意限制值常量，用于测试Scan操作的limit参数处理逻辑
  private ObjectStorage objectStorage; // 被测试的ObjectStorage实例，封装了对象存储的CRUD操作逻辑
  @Mock private ObjectStorageWrapper wrapper; // Mock的对象存储包装器，用于模拟底层对象存储接口的调用行为
  @Mock private SelectStatementHandler selectStatementHandler; // Mock的选择语句处理器，用于处理Get和Scan操作的查询逻辑
  @Mock private MutateStatementHandler mutateStatementHandler; // Mock的变更语句处理器，用于处理Put、Delete和Mutate操作的变更逻辑
  @Mock private OperationChecker operationChecker; // Mock的操作检查器，用于验证操作参数的合法性，在执行前进行参数校验
  @Mock private ScannerImpl scanner; // Mock的扫描器实现，用于模拟查询结果的遍历行为
  @Mock private Key partitionKey; // Mock的分区键，用于构建测试用的Get、Scan、Put、Delete操作的分区键参数

  @BeforeEach // 在每个测试方法执行前初始化测试环境，创建被测对象和Mock依赖
  public void setUp() throws Exception { // 测试设置方法，初始化Mock对象和ObjectStorage实例
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解，自动注入@Mock标注的字段
    Properties objectStorageConfigProperties = new Properties(); // 创建空的配置属性对象，用于初始化DatabaseConfig
    objectStorage = // 创建ObjectStorage实例，注入配置和所有依赖的Mock组件
        new ObjectStorage(
            new DatabaseConfig(objectStorageConfigProperties), // 使用空配置创建DatabaseConfig实例
            wrapper, // 注入Mock的对象存储包装器
            selectStatementHandler, // 注入Mock的选择语句处理器
            mutateStatementHandler, // 注入Mock的变更语句处理器
            operationChecker); // 注入Mock的操作检查器
  }

  @Test // 测试Get操作在没有条件表达式时的处理逻辑
  public void get_WithoutConjunction_ShouldHandledWithOriginalGet() throws ExecutionException { // 验证当Get操作不包含条件表达式时，应该直接使用原始的Get对象进行处理，不进行任何修改
    // Arrange
    Get get = // 构建一个不带条件表达式的Get操作对象，包含命名空间、表名、分区键和投影列
        Get.newBuilder()
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(partitionKey) // 设置分区键为Mock的partitionKey
            .projection("col1") // 设置投影列为"col1"，只查询该列的值
            .build(); // 构建Get对象
    when(selectStatementHandler.handle(any(Get.class))).thenReturn(scanner); // Mock selectStatementHandler的handle方法，当处理任意Get对象时返回Mock的scanner

    // Act
    Optional<Result> actual = objectStorage.get(get); // 执行Get操作，获取查询结果，返回Optional<Result>类型

    // Assert
    assertThat(actual.isPresent()).isFalse(); // 验证返回的Optional为空（因为Mock的scanner没有返回结果）
    ArgumentCaptor<Get> captor = ArgumentCaptor.forClass(Get.class); // 创建Get类型的参数捕获器，用于捕获selectStatementHandler.handle方法接收的参数
    verify(selectStatementHandler).handle(captor.capture()); // 验证selectStatementHandler.handle方法被调用，并捕获传入的Get参数
    Get actualGet = captor.getValue(); // 从捕获器中获取实际传入的Get对象
    assertThat(actualGet).isEqualTo(get); // 验证实际传入的Get对象与原始Get对象相等，证明没有进行任何修改
  }

  @Test // 测试Get操作在带条件表达式但不带投影时的处理逻辑
  public void get_WithConjunctionWithoutProjections_ShouldHandledWithoutProjections() // 验证当Get操作包含条件表达式但不包含投影列时，应该在处理后也不包含投影列
      throws ExecutionException { // 可能抛出ExecutionException异常，表示存储执行过程中的错误
    // Arrange
    Get get = // 构建一个带条件表达式但不带投影列的Get操作对象
        Get.newBuilder()
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(partitionKey) // 设置分区键为Mock的partitionKey
            .where(ConditionBuilder.column("col2").isLessThanInt(0)) // 设置条件表达式为col2 < 0
            .build(); // 构建Get对象
    when(selectStatementHandler.handle(any(Get.class))).thenReturn(scanner); // Mock selectStatementHandler的handle方法，当处理任意Get对象时返回Mock的scanner

    // Act
    Optional<Result> actual = objectStorage.get(get); // 执行Get操作，获取查询结果

    // Assert
    assertThat(actual.isPresent()).isFalse(); // 验证返回的Optional为空
    ArgumentCaptor<Get> captor = ArgumentCaptor.forClass(Get.class); // 创建Get类型的参数捕获器
    verify(selectStatementHandler).handle(captor.capture()); // 验证selectStatementHandler.handle方法被调用，并捕获传入的Get参数
    Get actualGet = captor.getValue(); // 从捕获器中获取实际传入的Get对象
    assertThat(actualGet.getProjections()).isEmpty(); // 验证实际传入的Get对象的投影列为空，证明没有添加投影列
  }

  @Test // 测试Get操作在带条件表达式和投影列时的处理逻辑
  public void get_WithConjunctionAndProjections_ShouldHandledWithExtendedProjections() // 验证当Get操作包含条件表达式和投影列时，应该将条件表达式中用到的列自动添加到投影列中
      throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange
    Get get = // 构建一个带条件表达式和投影列的Get操作对象
        Get.newBuilder()
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(partitionKey) // 设置分区键为Mock的partitionKey
            .projections("col1") // 设置投影列为"col1"
            .where(ConditionBuilder.column("col2").isLessThanInt(0)) // 设置条件表达式为col2 < 0，其中col2不在原始投影列中
            .build(); // 构建Get对象
    when(selectStatementHandler.handle(any(Get.class))).thenReturn(scanner); // Mock selectStatementHandler的handle方法，当处理任意Get对象时返回Mock的scanner

    // Act
    Optional<Result> actual = objectStorage.get(get); // 执行Get操作，获取查询结果

    // Assert
    assertThat(actual.isPresent()).isFalse(); // 验证返回的Optional为空
    ArgumentCaptor<Get> captor = ArgumentCaptor.forClass(Get.class); // 创建Get类型的参数捕获器
    verify(selectStatementHandler).handle(captor.capture()); // 验证selectStatementHandler.handle方法被调用，并捕获传入的Get参数
    Get actualGet = captor.getValue(); // 从捕获器中获取实际传入的Get对象
    assertThat(actualGet.getProjections()).containsExactlyInAnyOrder("col1", "col2"); // 验证实际传入的Get对象的投影列包含原始的"col1"和条件表达式中的"col2"，证明自动扩展了投影列
  }

  @Test // 测试Scan操作在带limit但不带条件表达式时的处理逻辑
  public void scan_WithLimitWithoutConjunction_ShouldHandledWithLimit() throws ExecutionException { // 验证当Scan操作包含limit但不包含条件表达式时，应该保留limit参数
    // Arrange
    Scan scan = Scan.newBuilder().namespace("ns").table("tbl").all().limit(ANY_LIMIT).build(); // 构建一个带limit但不带条件表达式的Scan操作对象
    when(selectStatementHandler.handle(scan)).thenReturn(scanner); // Mock selectStatementHandler的handle方法，当处理该Scan对象时返回Mock的scanner

    // Act
    Scanner actual = objectStorage.scan(scan); // 执行Scan操作，获取扫描器

    // Assert
    assertThat(actual).isInstanceOf(ScannerImpl.class); // 验证返回的Scanner是ScannerImpl类型
    ArgumentCaptor<Scan> captor = ArgumentCaptor.forClass(Scan.class); // 创建Scan类型的参数捕获器
    verify(selectStatementHandler).handle(captor.capture()); // 验证selectStatementHandler.handle方法被调用，并捕获传入的Scan参数
    Scan actualScan = captor.getValue(); // 从捕获器中获取实际传入的Scan对象
    assertThat(actualScan.getLimit()).isEqualTo(ANY_LIMIT); // 验证实际传入的Scan对象的limit值等于ANY_LIMIT，证明保留了limit参数
  }

  @Test // 测试Scan操作在带limit和条件表达式时的处理逻辑
  public void scan_WithLimitAndConjunction_ShouldHandledWithoutLimit() throws ExecutionException { // 验证当Scan操作包含limit和条件表达式时，应该移除limit参数，因为limit会在FilterableScanner中应用
    // Arrange
    Scan scan = // 构建一个带limit和条件表达式的Scan操作对象
        Scan.newBuilder()
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .all() // 设置扫描所有记录
            .where(mock(ConditionalExpression.class)) // 设置条件表达式为Mock的ConditionalExpression
            .limit(ANY_LIMIT) // 设置limit为ANY_LIMIT
            .build(); // 构建Scan对象
    when(selectStatementHandler.handle(scan)).thenReturn(scanner); // Mock selectStatementHandler的handle方法，当处理该Scan对象时返回Mock的scanner

    // Act
    Scanner actual = objectStorage.scan(scan); // 执行Scan操作，获取扫描器

    // Assert
    assertThat(actual).isInstanceOf(FilterableScanner.class); // 验证返回的Scanner是FilterableScanner类型，因为需要过滤条件
    ArgumentCaptor<Scan> captor = ArgumentCaptor.forClass(Scan.class); // 创建Scan类型的参数捕获器
    verify(selectStatementHandler).handle(captor.capture()); // 验证selectStatementHandler.handle方法被调用，并捕获传入的Scan参数
    Scan actualScan = captor.getValue(); // 从捕获器中获取实际传入的Scan对象
    assertThat(actualScan.getLimit()).isEqualTo(0); // 验证实际传入的Scan对象的limit值为0，证明移除了limit参数，limit将在FilterableScanner中应用
  }

  @Test // 测试Scan操作在带条件表达式但不带投影列时的处理逻辑
  public void scan_WithConjunctionWithoutProjections_ShouldHandledWithoutProjections() // 验证当Scan操作包含条件表达式但不包含投影列时，应该在处理后也不包含投影列
      throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange
    Scan scan = // 构建一个带条件表达式但不带投影列的Scan操作对象
        Scan.newBuilder()
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .all() // 设置扫描所有记录
            .where(ConditionBuilder.column("col2").isLessThanInt(0)) // 设置条件表达式为col2 < 0
            .build(); // 构建Scan对象
    when(selectStatementHandler.handle(scan)).thenReturn(scanner); // Mock selectStatementHandler的handle方法，当处理该Scan对象时返回Mock的scanner

    // Act
    Scanner actual = objectStorage.scan(scan); // 执行Scan操作，获取扫描器

    // Assert
    assertThat(actual).isInstanceOf(FilterableScanner.class); // 验证返回的Scanner是FilterableScanner类型，因为需要过滤条件
    ArgumentCaptor<Scan> captor = ArgumentCaptor.forClass(Scan.class); // 创建Scan类型的参数捕获器
    verify(selectStatementHandler).handle(captor.capture()); // 验证selectStatementHandler.handle方法被调用，并捕获传入的Scan参数
    Scan actualScan = captor.getValue(); // 从捕获器中获取实际传入的Scan对象
    assertThat(actualScan.getProjections()).isEmpty(); // 验证实际传入的Scan对象的投影列为空，证明没有添加投影列
  }

  @Test // 测试Scan操作在带条件表达式和投影列时的处理逻辑
  public void scan_WithConjunctionAndProjections_ShouldHandledWithExtendedProjections() // 验证当Scan操作包含条件表达式和投影列时，应该将条件表达式中用到的列自动添加到投影列中
      throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange
    Scan scan = // 构建一个带条件表达式和投影列的Scan操作对象
        Scan.newBuilder()
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .all() // 设置扫描所有记录
            .projections("col1") // 设置投影列为"col1"
            .where(ConditionBuilder.column("col2").isLessThanInt(0)) // 设置条件表达式为col2 < 0，其中col2不在原始投影列中
            .build(); // 构建Scan对象
    when(selectStatementHandler.handle(scan)).thenReturn(scanner); // Mock selectStatementHandler的handle方法，当处理该Scan对象时返回Mock的scanner

    // Act
    Scanner actual = objectStorage.scan(scan); // 执行Scan操作，获取扫描器

    // Assert
    assertThat(actual).isInstanceOf(FilterableScanner.class); // 验证返回的Scanner是FilterableScanner类型，因为需要过滤条件
    ArgumentCaptor<Scan> captor = ArgumentCaptor.forClass(Scan.class); // 创建Scan类型的参数捕获器
    verify(selectStatementHandler).handle(captor.capture()); // 验证selectStatementHandler.handle方法被调用，并捕获传入的Scan参数
    Scan actualScan = captor.getValue(); // 从捕获器中获取实际传入的Scan对象
    assertThat(actualScan.getProjections()).containsExactlyInAnyOrder("col1", "col2"); // 验证实际传入的Scan对象的投影列包含原始的"col1"和条件表达式中的"col2"，证明自动扩展了投影列
  }

  @Test // 测试Get操作在操作检查器抛出IllegalArgumentException时的异常传播
  public void
      get_IllegalArgumentExceptionThrownByOperationChecker_ShouldThrowIllegalArgumentException() // 验证当操作检查器在检查Get操作时抛出IllegalArgumentException，应该传播该异常
          throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange
    Get get = Get.newBuilder().namespace("ns").table("tbl").partitionKey(partitionKey).build(); // 构建一个Get操作对象
    doThrow(IllegalArgumentException.class).when(operationChecker).check(get); // Mock operationChecker的check方法，当检查该Get对象时抛出IllegalArgumentException

    // Act Assert
    assertThatThrownBy(() -> objectStorage.get(get)).isInstanceOf(IllegalArgumentException.class); // 验证调用objectStorage.get(get)会抛出IllegalArgumentException异常
  }

  @Test // 测试Scan操作在操作检查器抛出IllegalArgumentException时的异常传播
  public void
      scan_IllegalArgumentExceptionThrownByOperationChecker_ShouldThrowIllegalArgumentException() // 验证当操作检查器在检查Scan操作时抛出IllegalArgumentException，应该传播该异常
          throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange
    Scan scan = Scan.newBuilder().namespace("ns").table("tbl").partitionKey(partitionKey).build(); // 构建一个Scan操作对象
    doThrow(IllegalArgumentException.class).when(operationChecker).check(scan); // Mock operationChecker的check方法，当检查该Scan对象时抛出IllegalArgumentException

    // Act Assert
    assertThatThrownBy(() -> objectStorage.scan(scan)).isInstanceOf(IllegalArgumentException.class); // 验证调用objectStorage.scan(scan)会抛出IllegalArgumentException异常
  }

  @Test // 测试Put操作在操作检查器抛出IllegalArgumentException时的异常传播
  public void
      put_IllegalArgumentExceptionThrownByOperationChecker_ShouldThrowIllegalArgumentException() // 验证当操作检查器在检查Put操作时抛出IllegalArgumentException，应该传播该异常
          throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange
    Put put = Put.newBuilder().namespace("ns").table("tbl").partitionKey(partitionKey).build(); // 构建一个Put操作对象
    doThrow(IllegalArgumentException.class).when(operationChecker).check(put); // Mock operationChecker的check方法，当检查该Put对象时抛出IllegalArgumentException

    // Act Assert
    assertThatThrownBy(() -> objectStorage.put(put)).isInstanceOf(IllegalArgumentException.class); // 验证调用objectStorage.put(put)会抛出IllegalArgumentException异常
  }

  @Test // 测试批量Put操作在操作检查器抛出IllegalArgumentException时的异常传播
  public void
      put_MultiplePutsGiven_IllegalArgumentExceptionThrownByOperationChecker_ShouldThrowIllegalArgumentException() // 验证当操作检查器在检查批量Put操作时抛出IllegalArgumentException，应该传播该异常
          throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange
    Put put1 = Put.newBuilder().namespace("ns").table("tbl").partitionKey(partitionKey).build(); // 构建第一个Put操作对象
    Put put2 = Put.newBuilder().namespace("ns").table("tbl").partitionKey(partitionKey).build(); // 构建第二个Put操作对象

    doThrow(IllegalArgumentException.class).when(operationChecker).check(Arrays.asList(put1, put2)); // Mock operationChecker的check方法，当检查Put列表时抛出IllegalArgumentException

    // Act Assert
    assertThatThrownBy(() -> objectStorage.put(Arrays.asList(put1, put2))) // 验证调用objectStorage.put(Arrays.asList(put1, put2))会抛出IllegalArgumentException异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的是IllegalArgumentException异常
  }

  @Test // 测试Delete操作在操作检查器抛出IllegalArgumentException时的异常传播
  public void
      delete_IllegalArgumentExceptionThrownByOperationChecker_ShouldThrowIllegalArgumentException() // 验证当操作检查器在检查Delete操作时抛出IllegalArgumentException，应该传播该异常
          throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange
    Delete delete = // 构建一个Delete操作对象
        Delete.newBuilder().namespace("ns").table("tbl").partitionKey(partitionKey).build(); // 设置命名空间、表名和分区键
    doThrow(IllegalArgumentException.class).when(operationChecker).check(delete); // Mock operationChecker的check方法，当检查该Delete对象时抛出IllegalArgumentException

    // Act Assert
    assertThatThrownBy(() -> objectStorage.delete(delete)) // 验证调用objectStorage.delete(delete)会抛出IllegalArgumentException异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的是IllegalArgumentException异常
  }

  @Test // 测试批量Delete操作在操作检查器抛出IllegalArgumentException时的异常传播
  public void
      delete_MultipleDeletesGiven_IllegalArgumentExceptionThrownByOperationChecker_ShouldThrowIllegalArgumentException() // 验证当操作检查器在检查批量Delete操作时抛出IllegalArgumentException，应该传播该异常
          throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange
    Delete delete1 = // 构建第一个Delete操作对象
        Delete.newBuilder().namespace("ns").table("tbl").partitionKey(partitionKey).build(); // 设置命名空间、表名和分区键
    Delete delete2 = // 构建第二个Delete操作对象
        Delete.newBuilder().namespace("ns").table("tbl").partitionKey(partitionKey).build(); // 设置命名空间、表名和分区键

    doThrow(IllegalArgumentException.class) // Mock operationChecker的check方法，当检查Delete列表时抛出IllegalArgumentException
        .when(operationChecker)
        .check(Arrays.asList(delete1, delete2)); // 传入Delete列表进行参数检查

    // Act Assert
    assertThatThrownBy(() -> objectStorage.delete(Arrays.asList(delete1, delete2))) // 验证调用objectStorage.delete(Arrays.asList(delete1, delete2))会抛出IllegalArgumentException异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的是IllegalArgumentException异常
  }

  @Test // 测试Mutate操作在操作检查器抛出IllegalArgumentException时的异常传播
  public void
      mutate_IllegalArgumentExceptionThrownByOperationChecker_ShouldThrowIllegalArgumentException() // 验证当操作检查器在检查Mutate操作时抛出IllegalArgumentException，应该传播该异常
          throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange
    Put put = Put.newBuilder().namespace("ns").table("tbl").partitionKey(partitionKey).build(); // 构建一个Put操作对象
    Delete delete = // 构建一个Delete操作对象
        Delete.newBuilder().namespace("ns").table("tbl").partitionKey(partitionKey).build(); // 设置命名空间、表名和分区键

    doThrow(IllegalArgumentException.class) // Mock operationChecker的check方法，当检查Put和Delete的混合列表时抛出IllegalArgumentException
        .when(operationChecker)
        .check(Arrays.asList(put, delete)); // 传入Put和Delete的混合列表进行参数检查

    // Act Assert
    assertThatThrownBy(() -> objectStorage.mutate(Arrays.asList(put, delete))) // 验证调用objectStorage.mutate(Arrays.asList(put, delete))会抛出IllegalArgumentException异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的是IllegalArgumentException异常
  }
}