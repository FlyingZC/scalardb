package com.scalar.db.storage.objectstorage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.scalar.db.api.Result;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class ScannerImplTest { // ScannerImpl的单元测试类，用于测试ObjectStorage存储引擎中扫描器实现的各种场景，包括单条记录、多条记录、记录数量限制等核心功能

  @Mock ResultInterpreter resultInterpreter; // Mock对象，用于将ObjectStorageRecord解释为Result对象，模拟结果解释器的行为
  @Mock ObjectStorageRecord record1; // Mock对象，代表ObjectStorage存储引擎中的第一条记录
  @Mock ObjectStorageRecord record2; // Mock对象，代表ObjectStorage存储引擎中的第二条记录
  @Mock ObjectStorageRecord record3; // Mock对象，代表ObjectStorage存储引擎中的第三条记录
  @Mock ObjectStorageRecord record4; // Mock对象，代表ObjectStorage存储引擎中的第四条记录
  @Mock Result result1; // Mock对象，代表解释后的第一条结果
  @Mock Result result2; // Mock对象，代表解释后的第二条结果
  @Mock Result result3; // Mock对象，代表解释后的第三条结果
  @Mock Result result4; // Mock对象，代表解释后的第四条结果

  @BeforeEach
  public void setUp() throws Exception { // 每个测试方法执行前的初始化方法，用于初始化Mock对象并设置其行为
    MockitoAnnotations.openMocks(this).close(); // 初始化所有@Mock注解的字段，并自动关闭模拟对象

    when(resultInterpreter.interpret(record1)).thenReturn(result1); // 设置Mock行为：当解释record1时返回result1
    when(resultInterpreter.interpret(record2)).thenReturn(result2); // 设置Mock行为：当解释record2时返回result2
    when(resultInterpreter.interpret(record3)).thenReturn(result3); // 设置Mock行为：当解释record3时返回result3
    when(resultInterpreter.interpret(record4)).thenReturn(result4); // 设置Mock行为：当解释record4时返回result4
  }

  @Test
  public void one_WithSingleRecord_ShouldContainOnlyOneResult() { // 测试one()方法在只有一条记录时的行为，验证应该只返回一个结果
    // Arrange
    ScannerImpl scanner = buildScanner(Collections.singletonList(record1)); // 准备阶段：构建一个只包含record1的扫描器

    // Act
    Optional<Result> actualResult1 = scanner.one(); // 执行阶段：调用one()方法获取第一条结果
    Optional<Result> emptyResult = scanner.one(); // 执行阶段：再次调用one()方法，应该返回空结果

    // Assert
    assertThat(actualResult1).contains(result1); // 断言：验证第一次调用返回result1
    assertThat(emptyResult).isEmpty(); // 断言：验证第二次调用返回空结果
  }

  @Test
  public void all_WithSingleRecord_ShouldContainOnlyOneResult() { // 测试all()方法在只有一条记录时的行为，验证应该只返回一个结果
    // Arrange
    ScannerImpl scanner = buildScanner(Collections.singletonList(record1)); // 准备阶段：构建一个只包含record1的扫描器

    // Act
    List<Result> actualResults = scanner.all(); // 执行阶段：调用all()方法获取所有结果
    List<Result> emptyResults = scanner.all(); // 执行阶段：再次调用all()方法，应该返回空结果列表

    // Assert
    assertThat(actualResults).containsExactly(result1); // 断言：验证第一次调用返回包含result1的列表
    assertThat(emptyResults).isEmpty(); // 断言：验证第二次调用返回空列表
  }

  @Test
  public void all_WithMultipleRecords_ShouldReturnAllResults() { // 测试all()方法在有多条记录时的行为，验证应该返回所有结果
    // Arrange
    ScannerImpl scanner = buildScanner(Arrays.asList(record1, record2, record3, record4)); // 准备阶段：构建包含4条记录的扫描器

    // Act
    List<Result> actualResults = scanner.all(); // 执行阶段：调用all()方法获取所有结果

    // Assert
    assertThat(actualResults).containsExactly(result1, result2, result3, result4); // 断言：验证返回包含所有4个结果的列表，顺序一致
  }

  @Test
  public void one_WithMultipleRecords_ShouldReturnAllResults() { // 测试one()方法在有多条记录时的行为，通过多次调用one()逐个获取所有结果
    // Arrange
    ScannerImpl scanner = buildScanner(Arrays.asList(record1, record2, record3, record4)); // 准备阶段：构建包含4条记录的扫描器

    // Act
    Optional<Result> actualResult1 = scanner.one(); // 执行阶段：第一次调用one()获取第一个结果
    Optional<Result> actualResult2 = scanner.one(); // 执行阶段：第二次调用one()获取第二个结果
    Optional<Result> actualResult3 = scanner.one(); // 执行阶段：第三次调用one()获取第三个结果
    Optional<Result> actualResult4 = scanner.one(); // 执行阶段：第四次调用one()获取第四个结果
    Optional<Result> actualResult5 = scanner.one(); // 执行阶段：第五次调用one()，应该返回空结果

    // Assert
    assertThat(actualResult1).contains(result1); // 断言：验证第一次调用返回result1
    assertThat(actualResult2).contains(result2); // 断言：验证第二次调用返回result2
    assertThat(actualResult3).contains(result3); // 断言：验证第三次调用返回result3
    assertThat(actualResult4).contains(result4); // 断言：验证第四次调用返回result4
    assertThat(actualResult5).isEmpty(); // 断言：验证第五次调用返回空结果
  }

  @Test
  public void oneAndAll_WithMultipleRecords_ShouldReturnAllResults() { // 测试混合使用one()和all()方法的行为，验证两种方法可以协同工作
    // Arrange
    ScannerImpl scanner = buildScanner(Arrays.asList(record1, record2, record3, record4)); // 准备阶段：构建包含4条记录的扫描器

    // Act
    Optional<Result> oneResult = scanner.one(); // 执行阶段：先调用one()获取第一个结果
    List<Result> remainingResults = scanner.all(); // 执行阶段：再调用all()获取剩余的所有结果
    Optional<Result> emptyResultForOne = scanner.one(); // 执行阶段：再次调用one()，应该返回空结果
    List<Result> emptyResultForAll = scanner.all(); // 执行阶段：再次调用all()，应该返回空列表

    // Assert
    assertThat(oneResult).contains(result1); // 断言：验证one()返回result1
    assertThat(remainingResults).containsExactly(result2, result3, result4); // 断言：验证all()返回剩余的3个结果
    assertThat(emptyResultForOne).isEmpty(); // 断言：验证后续one()调用返回空结果
    assertThat(emptyResultForAll).isEmpty(); // 断言：验证后续all()调用返回空列表
  }

  @Test
  public void one_WithNoRecord_ShouldReturnEmpty() { // 测试one()方法在没有记录时的行为，验证应该返回空结果
    // Arrange
    ScannerImpl scanner = buildScanner(Collections.emptyList()); // 准备阶段：构建一个不包含任何记录的扫描器

    // Act
    Optional<Result> oneResult = scanner.one(); // 执行阶段：调用one()方法

    // Assert
    assertThat(oneResult).isEmpty(); // 断言：验证返回空结果
  }

  @Test
  public void all_WithNoRecord_ShouldReturnEmpty() { // 测试all()方法在没有记录时的行为，验证应该返回空列表
    // Arrange
    ScannerImpl scanner = buildScanner(Collections.emptyList()); // 准备阶段：构建一个不包含任何记录的扫描器

    // Act
    List<Result> allResults = scanner.all(); // 执行阶段：调用all()方法

    // Assert
    assertThat(allResults).isEmpty(); // 断言：验证返回空列表
  }

  @Test
  public void one_WithRecordCountLimit_ShouldReturnLimitedResults() { // 测试one()方法在设置记录数量限制时的行为，验证应该只返回限制数量的结果
    // Arrange
    ScannerImpl scanner =
        buildScannerWithLimit(Arrays.asList(record1, record2, record3, record4), 2); // 准备阶段：构建包含4条记录但限制为2条的扫描器

    // Act
    Optional<Result> actualResult1 = scanner.one(); // 执行阶段：第一次调用one()获取第一个结果
    Optional<Result> actualResult2 = scanner.one(); // 执行阶段：第二次调用one()获取第二个结果
    Optional<Result> actualResult3 = scanner.one(); // 执行阶段：第三次调用one()，应该返回空结果

    // Assert
    assertThat(actualResult1).contains(result1); // 断言：验证第一次调用返回result1
    assertThat(actualResult2).contains(result2); // 断言：验证第二次调用返回result2
    assertThat(actualResult3).isEmpty(); // 断言：验证第三次调用返回空结果
  }

  @Test
  public void all_WithRecordCountLimit_ShouldReturnLimitedResults() { // 测试all()方法在设置记录数量限制时的行为，验证应该只返回限制数量的结果
    // Arrange
    ScannerImpl scanner =
        buildScannerWithLimit(Arrays.asList(record1, record2, record3, record4), 2); // 准备阶段：构建包含4条记录但限制为2条的扫描器

    // Act
    List<Result> actualResults = scanner.all(); // 执行阶段：调用all()方法获取所有结果

    // Assert
    assertThat(actualResults).containsExactly(result1, result2); // 断言：验证只返回前2个结果
  }

  @Test
  public void oneAndAll_WithRecordCountLimit_ShouldReturnLimitedResults() { // 测试混合使用one()和all()方法在设置记录数量限制时的行为
    // Arrange
    ScannerImpl scanner =
        buildScannerWithLimit(Arrays.asList(record1, record2, record3, record4), 3); // 准备阶段：构建包含4条记录但限制为3条的扫描器

    // Act
    Optional<Result> oneResult = scanner.one(); // 执行阶段：先调用one()获取第一个结果
    List<Result> remainingResults = scanner.all(); // 执行阶段：再调用all()获取剩余的结果（受限制影响）

    // Assert
    assertThat(oneResult).contains(result1); // 断言：验证one()返回result1
    assertThat(remainingResults).containsExactly(result2, result3); // 断言：验证all()返回剩余的2个结果（总共3条，已用1条）
  }

  @Test
  public void all_WithZeroRecordCountLimit_ShouldReturnAllResults() { // 测试all()方法在记录数量限制为0时的行为，验证应该返回所有结果（0表示无限制）
    // Arrange
    ScannerImpl scanner = buildScannerWithLimit(Arrays.asList(record1, record2, record3), 0); // 准备阶段：构建包含3条记录且限制为0（无限制）的扫描器

    // Act
    List<Result> actualResults = scanner.all(); // 执行阶段：调用all()方法获取所有结果

    // Assert
    assertThat(actualResults).containsExactly(result1, result2, result3); // 断言：验证返回所有3个结果
  }

  private ScannerImpl buildScanner(List<ObjectStorageRecord> records) { // 辅助方法：构建ScannerImpl实例，不设置记录数量限制
    return buildScannerWithLimit(records, 0); // 调用带限制的构建方法，传入0表示无限制
  }

  private ScannerImpl buildScannerWithLimit(List<ObjectStorageRecord> records, int limit) { // 辅助方法：构建ScannerImpl实例，并设置记录数量限制
    List<ObjectStorageRecord> recordList = new ArrayList<>(records); // 创建记录列表的副本，确保迭代器独立
    Iterator<ObjectStorageRecord> iterator = recordList.iterator(); // 获取记录列表的迭代器
    return new ScannerImpl(iterator, resultInterpreter, limit); // 创建并返回ScannerImpl实例，传入迭代器、结果解释器和限制数量
  }
}