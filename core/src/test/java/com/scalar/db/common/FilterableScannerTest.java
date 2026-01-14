package com.scalar.db.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.scalar.db.api.ConditionBuilder;
import com.scalar.db.api.Result;
import com.scalar.db.api.Scan;
import com.scalar.db.api.Scanner;
import com.scalar.db.api.Selection.Conjunction;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.IntColumn;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class FilterableScannerTest { // FilterableScanner单元测试类，用于测试可过滤扫描器的核心功能，包括条件过滤、限制控制、迭代器行为等关键特性

  @Mock private Scan scan; // 模拟的Scan对象，用于测试扫描操作的配置参数（如过滤条件、限制数量等）
  @Mock private Scanner scanner; // 模拟的Scanner对象，作为底层数据源，提供实际的扫描结果流
  @Mock private Result result1, result2, result3; // 模拟的Result对象，用于构造测试数据，分别代表col值为0、1、2的三条记录

  @BeforeEach // 在每个测试方法执行前运行，用于初始化测试环境和模拟对象
  public void setUp() throws Exception { // 测试设置方法，配置Mock对象的行为以准备测试数据
    MockitoAnnotations.openMocks(this).close(); // 初始化所有带@Mock注解的字段，创建模拟对象

    when(scanner.one()) // 配置scanner的one()方法，模拟返回一系列Result对象
        .thenReturn(Optional.of(result1)) // 第一次调用返回result1（col=0，将被过滤）
        .thenReturn(Optional.of(result2)) // 第二次调用返回result2（col=1，满足条件）
        .thenReturn(Optional.of(result3)) // 第三次调用返回result3（col=2，满足条件）
        .thenReturn(Optional.empty()); // 第四次调用返回空，表示数据流结束
    when(result1.getColumns()).thenReturn(ImmutableMap.of("col", IntColumn.of("col", 0))); // 配置result1的列数据，col值为0（不满足大于0的条件）
    when(result2.getColumns()).thenReturn(ImmutableMap.of("col", IntColumn.of("col", 1))); // 配置result2的列数据，col值为1（满足大于0的条件）
    when(result3.getColumns()).thenReturn(ImmutableMap.of("col", IntColumn.of("col", 2))); // 配置result3的列数据，col值为2（满足大于0的条件）
    when(scan.getConjunctions()) // 配置scan的过滤条件
        .thenReturn( // 返回包含一个合取条件的集合
            ImmutableSet.of(Conjunction.of(ConditionBuilder.column("col").isGreaterThanInt(0)))); // 条件为：col列的值必须大于0
  }

  @Test // 标记为测试方法
  public void one_ShouldReturnResult() throws ExecutionException { // 测试one()方法的基本功能：验证能够正确过滤并返回满足条件的单个结果
    // Arrange // 准备阶段：创建测试所需的FilterableScanner实例
    FilterableScanner filterableScanner = new FilterableScanner(scan, scanner); // 使用scan配置和scanner数据源创建可过滤扫描器

    // Act // 执行阶段：调用one()方法多次，获取过滤后的结果
    Optional<Result> actual1 = filterableScanner.one(); // 第一次调用one()，应该跳过result1（col=0不满足条件），返回result2
    Optional<Result> actual2 = filterableScanner.one(); // 第二次调用one()，应该返回result3（col=2满足条件）
    Optional<Result> actual3 = filterableScanner.one(); // 第三次调用one()，应该返回空（没有更多满足条件的结果）

    // Assert // 断言阶段：验证结果是否符合预期
    assertThat(actual1).isPresent(); // 验证第一次调用的结果存在（非空）
    assertThat(actual1.get()).isEqualTo(result2); // 验证第一次调用的结果确实是result2（跳过了不满足条件的result1）
    assertThat(actual2).isPresent(); // 验证第二次调用的结果存在
    assertThat(actual2.get()).isEqualTo(result3); // 验证第二次调用的结果是result3
    assertThat(actual3).isNotPresent(); // 验证第三次调用的结果为空（已无更多数据）
    verify(scanner, times(4)).one(); // 验证底层scanner的one()方法被调用了4次（3个结果+1次空返回），证明过滤逻辑正确执行
  }

  @Test // 标记为测试方法
  public void one_AfterExceedingLimit_ShouldReturnEmpty() throws ExecutionException { // 测试one()方法在超过限制数量后的行为：验证能够正确应用limit限制
    // Arrange // 准备阶段：配置limit限制为1，创建FilterableScanner实例
    when(scan.getLimit()).thenReturn(1); // 配置scan的limit为1，表示最多只返回1条满足条件的结果
    FilterableScanner filterableScanner = new FilterableScanner(scan, scanner); // 创建带limit限制的可过滤扫描器

    // Act // 执行阶段：调用one()方法两次
    Optional<Result> actual1 = filterableScanner.one(); // 第一次调用one()，应该返回result2（第一条满足条件的记录）
    Optional<Result> actual2 = filterableScanner.one(); // 第二次调用one()，应该返回空（已达到limit限制）

    // Assert // 断言阶段：验证limit限制是否生效
    assertThat(actual1).isPresent(); // 验证第一次调用的结果存在
    assertThat(actual1.get()).isEqualTo(result2); // 验证第一次调用的结果是result2
    assertThat(actual2).isNotPresent(); // 验证第二次调用的结果为空（因为limit=1）
    verify(scanner, times(2)).one(); // 验证底层scanner的one()方法只被调用了2次（获取result2+确认无更多数据），证明limit限制生效，不会继续扫描
  }

  @Test // 标记为测试方法
  public void all_ShouldReturnResults() throws ExecutionException { // 测试all()方法的基本功能：验证能够一次性返回所有满足条件的结果
    // Arrange // 准备阶段：创建FilterableScanner实例
    FilterableScanner filterableScanner = new FilterableScanner(scan, scanner); // 创建可过滤扫描器，无limit限制

    // Act // 执行阶段：调用all()方法两次，验证扫描器的状态管理
    List<Result> results1 = filterableScanner.all(); // 第一次调用all()，应该返回所有满足条件的结果（result2和result3）
    List<Result> results2 = filterableScanner.all(); // 第二次调用all()，应该返回空列表（数据已耗尽）

    // Assert // 断言阶段：验证all()方法的行为
    assertThat(results1.size()).isEqualTo(2); // 验证第一次调用返回2条结果（result2和result3，result1被过滤）
    assertThat(results1.get(0)).isEqualTo(result2); // 验证第一条结果是result2
    assertThat(results1.get(1)).isEqualTo(result3); // 验证第二条结果是result3
    assertThat(results2).isEmpty(); // 验证第二次调用返回空列表（数据已耗尽）
    verify(scanner, times(5)).one(); // 验证底层scanner的one()方法被调用了5次（3个原始结果+2次确认空），证明all()方法扫描了所有数据
  }

  @Test // 标记为测试方法
  public void all_WithLimit_ShouldReturnLimitedResults() throws ExecutionException { // 测试all()方法在有限制时的行为：验证limit限制对all()方法的约束
    // Arrange // 准备阶段：配置limit限制为1，创建FilterableScanner实例
    when(scan.getLimit()).thenReturn(1); // 配置scan的limit为1，表示最多只返回1条满足条件的结果
    FilterableScanner filterableScanner = new FilterableScanner(scan, scanner); // 创建带limit限制的可过滤扫描器

    // Act // 执行阶段：调用all()方法两次
    List<Result> results1 = filterableScanner.all(); // 第一次调用all()，应该返回1条结果（result2）
    List<Result> results2 = filterableScanner.all(); // 第二次调用all()，应该返回空列表（已达到limit限制）

    // Assert // 断言阶段：验证limit限制对all()方法的约束
    assertThat(results1.size()).isEqualTo(1); // 验证第一次调用只返回1条结果（受limit=1限制）
    assertThat(results1.get(0)).isEqualTo(result2); // 验证返回的结果是result2
    assertThat(results2).isEmpty(); // 验证第二次调用返回空列表
    verify(scanner, times(2)).one(); // 验证底层scanner的one()方法只被调用了2次，证明limit限制生效，all()方法不会扫描超过limit数量的数据
  }

  @Test // 标记为测试方法
  public void iterator_ShouldReturnResults() throws ExecutionException { // 测试iterator()方法的功能：验证迭代器能够正确遍历满足条件的结果
    // Arrange // 准备阶段：创建FilterableScanner实例
    FilterableScanner filterableScanner = new FilterableScanner(scan, scanner); // 创建可过滤扫描器

    // Act // 执行阶段：获取迭代器
    Iterator<Result> iterator = filterableScanner.iterator(); // 获取结果迭代器，用于逐个访问满足条件的结果

    // Assert // 断言阶段：验证迭代器的行为
    assertThat(iterator.hasNext()).isTrue(); // 验证迭代器有下一个元素（result2）
    assertThat(iterator.next()).isEqualTo(result2); // 验证第一个元素是result2（跳过了不满足条件的result1）
    assertThat(iterator.hasNext()).isTrue(); // 验证迭代器还有下一个元素（result3）
    assertThat(iterator.next()).isEqualTo(result3); // 验证第二个元素是result3
    assertThat(iterator.hasNext()).isFalse(); // 验证迭代器没有更多元素（数据已耗尽）
    assertThatThrownBy(iterator::next).isInstanceOf(NoSuchElementException.class); // 验证在无元素时调用next()会抛出NoSuchElementException异常
    verify(scanner, times(5)).one(); // 验证底层scanner的one()方法被调用了5次，证明迭代器正确遍历了所有数据
  }
}
