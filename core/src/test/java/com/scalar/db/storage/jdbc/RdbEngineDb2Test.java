package com.scalar.db.storage.jdbc; // 声明包路径，该测试类位于JDBC存储实现的测试包中

import static org.assertj.core.api.Assertions.assertThatCode; // 静态导入AssertJ的断言方法，用于验证代码执行不抛出异常
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 静态导入AssertJ的断言方法，用于验证代码执行抛出预期异常
import static org.mockito.Mockito.when; // 静态导入Mockito的when方法，用于配置模拟对象的行为

import com.scalar.db.api.Scan; // 导入Scan接口，用于定义扫描操作
import com.scalar.db.api.ScanAll; // 导入ScanAll类，表示扫描所有记录的操作
import com.scalar.db.api.TableMetadata; // 导入TableMetadata类，表示表的元数据信息
import com.scalar.db.io.DataType; // 导入DataType枚举，定义支持的数据类型
import java.util.Arrays; // 导入Arrays工具类，用于创建和操作数组
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记在每个测试方法执行前运行的方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于创建模拟对象
import org.mockito.MockitoAnnotations; // 导入MockitoAnnotations工具类，用于初始化模拟对象

public class RdbEngineDb2Test { // 测试类声明，用于测试RdbEngineDb2（DB2数据库引擎）的行为

  @Mock private ScanAll scanAll; // 使用Mockito创建ScanAll的模拟对象，用于测试扫描操作
  @Mock private TableMetadata metadata; // 使用Mockito创建TableMetadata的模拟对象，用于测试表元数据查询

  private RdbEngineDb2 rdbEngineDb2; // 声明RdbEngineDb2实例变量，这是被测试的DB2数据库引擎对象

  @BeforeEach // 注解标记该方法在每个测试方法执行前运行，用于初始化测试环境
  public void setUp() throws Exception { // 测试前置设置方法，抛出通用异常以处理可能的初始化错误
    MockitoAnnotations.openMocks(this).close(); // 初始化当前类中所有@Mock注解的模拟对象
    rdbEngineDb2 = new RdbEngineDb2(); // 创建RdbEngineDb2实例，准备进行测试
  }

  @Test // 标记测试方法，验证当跨分区扫描包含BLOB列排序时应抛出异常
  public void
      throwIfCrossPartitionScanOrderingOnBlobColumnNotSupported_WithBlobOrdering_ShouldThrowException() { // 测试方法名称描述测试场景：当包含BLOB列排序时应抛出异常
    // Arrange // 测试准备阶段注释，标记测试数据的准备
    Scan.Ordering blobOrdering = Scan.Ordering.asc("blob_column"); // 创建一个BLOB列的升序排序条件
    Scan.Ordering intOrdering = Scan.Ordering.desc("int_column"); // 创建一个整数列的降序排序条件

    when(scanAll.getOrderings()).thenReturn(Arrays.asList(intOrdering, blobOrdering)); // 配置模拟对象返回包含整数和BLOB列的排序列表
    when(metadata.getColumnDataType("blob_column")).thenReturn(DataType.BLOB); // 配置模拟对象返回blob_column的数据类型为BLOB
    when(metadata.getColumnDataType("int_column")).thenReturn(DataType.INT); // 配置模拟对象返回int_column的数据类型为INT

    // Act & Assert // 测试执行和断言阶段注释，标记执行操作和验证结果
    assertThatThrownBy( // 使用AssertJ验证执行指定代码块时会抛出异常
            () ->
                rdbEngineDb2.throwIfCrossPartitionScanOrderingOnBlobColumnNotSupported( // 调用被测试方法，验证跨分区扫描时BLOB列排序是否受支持
                    scanAll, metadata)) // 传入模拟的扫描对象和表元数据
        .isInstanceOf(UnsupportedOperationException.class) // 断言抛出的异常类型为UnsupportedOperationException
        .hasMessageContaining("blob_column"); // 断言异常消息包含"blob_column"字符串，确认异常信息正确
  }

  @Test // 标记测试方法，验证当跨分区扫描不包含BLOB列排序时不应抛出异常
  public void
      throwIfCrossPartitionScanOrderingOnBlobColumnNotSupported_WithoutBlobOrdering_ShouldNotThrowException() { // 测试方法名称描述测试场景：当不包含BLOB列排序时不应抛出异常
    // Arrange // 测试准备阶段注释，标记测试数据的准备
    Scan.Ordering intOrdering = Scan.Ordering.asc("int_column"); // 创建一个整数列的升序排序条件
    Scan.Ordering textOrdering = Scan.Ordering.desc("text_column"); // 创建一个文本列的降序排序条件

    when(scanAll.getOrderings()).thenReturn(Arrays.asList(intOrdering, textOrdering)); // 配置模拟对象返回包含整数和文本列的排序列表（不包含BLOB）
    when(metadata.getColumnDataType("int_column")).thenReturn(DataType.INT); // 配置模拟对象返回int_column的数据类型为INT
    when(metadata.getColumnDataType("text_column")).thenReturn(DataType.TEXT); // 配置模拟对象返回text_column的数据类型为TEXT

    // Act & Assert // 测试执行和断言阶段注释，标记执行操作和验证结果
    assertThatCode( // 使用AssertJ验证执行指定代码块时不会抛出异常
            () ->
                rdbEngineDb2.throwIfCrossPartitionScanOrderingOnBlobColumnNotSupported( // 调用被测试方法，验证跨分区扫描时BLOB列排序是否受支持
                    scanAll, metadata)) // 传入模拟的扫描对象和表元数据
        .doesNotThrowAnyException(); // 断言代码执行时不抛出任何异常
  }

  @Test // 标记测试方法，验证当跨分区扫描没有任何排序条件时不应抛出异常
  public void
      throwIfCrossPartitionScanOrderingOnBlobColumnNotSupported_WithNoOrderings_ShouldNotThrowException() { // 测试方法名称描述测试场景：当没有排序条件时不应抛出异常
    // Arrange // 测试准备阶段注释，标记测试数据的准备
    when(scanAll.getOrderings()).thenReturn(Arrays.asList()); // 配置模拟对象返回空的排序列表，表示没有任何排序条件

    // Act & Assert // 测试执行和断言阶段注释，标记执行操作和验证结果
    assertThatCode( // 使用AssertJ验证执行指定代码块时不会抛出异常
            () ->
                rdbEngineDb2.throwIfCrossPartitionScanOrderingOnBlobColumnNotSupported( // 调用被测试方法，验证跨分区扫描时BLOB列排序是否受支持
                    scanAll, metadata)) // 传入模拟的扫描对象和表元数据
        .doesNotThrowAnyException(); // 断言代码执行时不抛出任何异常
  }

  @Test // 标记测试方法，验证当跨分区扫描包含多个BLOB列排序时应为第一个BLOB列抛出异常
  public void
      throwIfCrossPartitionScanOrderingOnBlobColumnNotSupported_WithMultipleBlobOrderings_ShouldThrowForFirst() { // 测试方法名称描述测试场景：当有多个BLOB列排序时应为第一个抛出异常
    // Arrange // 测试准备阶段注释，标记测试数据的准备
    Scan.Ordering blobOrdering1 = Scan.Ordering.asc("blob_column1"); // 创建第一个BLOB列的升序排序条件
    Scan.Ordering blobOrdering2 = Scan.Ordering.desc("blob_column2"); // 创建第二个BLOB列的降序排序条件

    when(scanAll.getOrderings()).thenReturn(Arrays.asList(blobOrdering1, blobOrdering2)); // 配置模拟对象返回包含两个BLOB列的排序列表
    when(metadata.getColumnDataType("blob_column1")).thenReturn(DataType.BLOB); // 配置模拟对象返回blob_column1的数据类型为BLOB
    when(metadata.getColumnDataType("blob_column2")).thenReturn(DataType.BLOB); // 配置模拟对象返回blob_column2的数据类型为BLOB

    // Act & Assert // 测试执行和断言阶段注释，标记执行操作和验证结果
    assertThatThrownBy( // 使用AssertJ验证执行指定代码块时会抛出异常
            () ->
                rdbEngineDb2.throwIfCrossPartitionScanOrderingOnBlobColumnNotSupported( // 调用被测试方法，验证跨分区扫描时BLOB列排序是否受支持
                    scanAll, metadata)) // 传入模拟的扫描对象和表元数据
        .isInstanceOf(UnsupportedOperationException.class) // 断言抛出的异常类型为UnsupportedOperationException
        .hasMessageContaining("blob_column1"); // 断言异常消息包含"blob_column1"字符串，确认只对第一个BLOB列抛出异常
  }
} // 类定义结束，大括号关闭RdbEngineDb2Test类