package com.scalar.db.dataloader.core.util; // 指定当前测试类所在的数据加载器核心工具包

import static org.junit.jupiter.api.Assertions.assertEquals; // 导入JUnit断言工具,用于验证预期值与实际值相等
import static org.junit.jupiter.api.Assertions.assertNull; // 导入JUnit断言工具,用于验证对象为null
import static org.junit.jupiter.api.Assertions.assertThrows; // 导入JUnit断言工具,用于验证抛出预期异常
import static org.mockito.Mockito.when; // 导入Mockito工具,用于配置模拟对象的行为

import com.fasterxml.jackson.databind.node.ObjectNode; // 导入Jackson库的ObjectNode类,用于表示JSON对象节点
import com.scalar.db.api.TableMetadata; // 导入ScalarDB的表元数据接口,用于获取表的列信息
import com.scalar.db.dataloader.core.ColumnInfo; // 导入数据加载器的列信息类,用于描述列的属性
import com.scalar.db.dataloader.core.ColumnKeyValue; // 导入数据加载器的列键值类,用于表示列名和值的映射
import com.scalar.db.dataloader.core.DataLoaderError; // 导入数据加载器错误枚举,用于定义各种错误类型
import com.scalar.db.dataloader.core.UnitTestUtils; // 导入单元测试工具类,提供测试数据和辅助方法
import com.scalar.db.dataloader.core.exception.ColumnParsingException; // 导入列解析异常,表示列数据解析失败
import com.scalar.db.dataloader.core.exception.KeyParsingException; // 导入键解析异常,表示键数据解析失败
import com.scalar.db.io.BigIntColumn; // 导入ScalarDB的BigInt列类型,用于表示大整数
import com.scalar.db.io.BlobColumn; // 导入ScalarDB的Blob列类型,用于表示二进制大对象
import com.scalar.db.io.BooleanColumn; // 导入ScalarDB的Boolean列类型,用于表示布尔值
import com.scalar.db.io.DataType; // 导入ScalarDB的数据类型枚举,定义支持的所有数据类型
import com.scalar.db.io.DoubleColumn; // 导入ScalarDB的Double列类型,用于表示双精度浮点数
import com.scalar.db.io.FloatColumn; // 导入ScalarDB的Float列类型,用于表示单精度浮点数
import com.scalar.db.io.IntColumn; // 导入ScalarDB的Int列类型,用于表示整数
import com.scalar.db.io.Key; // 导入ScalarDB的Key类,用于表示数据库键(包含分区键和聚类键)
import com.scalar.db.io.TextColumn; // 导入ScalarDB的Text列类型,用于表示文本字符串
import java.nio.charset.StandardCharsets; // 导入Java标准字符集类,用于指定字符编码
import java.util.ArrayList; // 导入Java的ArrayList集合类,用于动态数组
import java.util.Base64; // 导入Java的Base64工具类,用于Base64编码解码
import java.util.Collections; // 导入Java的Collections工具类,提供集合操作的静态方法
import java.util.HashSet; // 导入Java的HashSet集合类,用于哈希集合
import java.util.List; // 导入Java的List接口,用于列表集合
import java.util.Map; // 导入Java的Map接口,用于键值对映射
import java.util.Optional; // 导入Java的Optional类,用于可能为null的容器对象
import java.util.Set; // 导入Java的Set接口,用于不重复元素的集合
import org.junit.jupiter.api.Test; // 导入JUnit的Test注解,标识测试方法
import org.junit.jupiter.api.extension.ExtendWith; // 导入JUnit的ExtendWith注解,用于扩展测试功能
import org.mockito.Mock; // 导入Mockito的Mock注解,用于创建模拟对象
import org.mockito.junit.jupiter.MockitoExtension; // 导入Mockito的JUnit5扩展,集成Mockito到JUnit5

/**
 * Unit tests for the KeyUtils class which handles parsing and creation of database keys. Tests
 * cover various data types and key creation scenarios including partition and clustering keys.
 */ // KeyUtils类的单元测试,该类负责解析和创建数据库键,测试覆盖各种数据类型和键创建场景,包括分区键和聚类键
@ExtendWith(MockitoExtension.class) // 使用Mockito扩展来支持模拟对象的创建和管理
class KeyUtilsTest { // KeyUtils工具类的单元测试类,用于验证键解析和创建功能的正确性

  @Mock private TableMetadata tableMetadata; // 使用Mockito创建TableMetadata的模拟对象,用于模拟表元数据
  private static final Map<String, DataType> dataTypeByColumnName = UnitTestUtils.getColumnData(); // 静态常量,存储列名到数据类型的映射,从单元测试工具获取
  private static final ObjectNode sourceRecord = UnitTestUtils.getOutputDataWithMetadata(); // 静态常量,存储包含元数据的源记录JSON对象

  /** Tests that parsing a null key value returns null. */ // 测试解析null键值时返回null
  @Test // 标识这是一个测试方法
  void parseKeyValue_nullKeyValue_returnsNull() throws KeyParsingException { // 测试方法:验证当键值为null时,parseKeyValue方法返回null
    assertNull(KeyUtils.parseKeyValue(null, null, null, tableMetadata)); // 调用KeyUtils.parseKeyValue方法并传入null参数,断言返回值为null
  }

  /**
   * Tests that attempting to parse a key value with an invalid column name throws
   * KeyParsingException. The exception should contain appropriate error message with namespace and
   * table details.
   */ // 测试当列名无效时,解析键值应抛出KeyParsingException,异常消息应包含命名空间和表详细信息
  @Test // 标识这是一个测试方法
  void parseKeyValue_invalidColumnName_throwsKeyParsingException() { // 测试方法:验证当列名无效时,parseKeyValue方法抛出KeyParsingException
    String columnName = "invalidColumn"; // 定义一个不存在的列名
    ColumnKeyValue keyValue = new ColumnKeyValue(columnName, "value"); // 创建列键值对象,使用不存在的列名
    when(tableMetadata.getColumnDataType(columnName)).thenReturn(null); // 配置模拟对象,当查询列名时返回null,表示列不存在

    KeyParsingException exception = // 捕获KeyParsingException异常
        assertThrows( // 断言会抛出指定类型的异常
            KeyParsingException.class, // 指定期望抛出的异常类型
            () -> KeyUtils.parseKeyValue(keyValue, "namespace", "table", tableMetadata)); // 执行会抛出异常的lambda表达式
    assertEquals( // 断言异常消息与预期消息相等
        DataLoaderError.INVALID_COLUMN_NON_EXISTENT.buildMessage(columnName, "table", "namespace"), // 构建预期的错误消息,包含列名、表名和命名空间
        exception.getMessage()); // 获取实际异常消息
  }

  /** Tests successful parsing of a valid key value with TEXT data type. */ // 测试成功解析TEXT数据类型的有效键值
  @Test // 标识这是一个测试方法
  void parseKeyValue_validKeyValue_returnsKey() throws KeyParsingException { // 测试方法:验证解析有效键值时返回正确的Key对象
    String columnName = "columnName"; // 定义列名
    String value = "value"; // 定义列值
    ColumnKeyValue keyValue = new ColumnKeyValue(columnName, value); // 创建列键值对象
    DataType dataType = DataType.TEXT; // 定义数据类型为TEXT
    when(tableMetadata.getColumnDataType(columnName)).thenReturn(dataType); // 配置模拟对象,当查询列名时返回TEXT类型

    Key expected = Key.newBuilder().add(TextColumn.of(columnName, value)).build(); // 构建预期的Key对象,包含TEXT列
    Key actual = KeyUtils.parseKeyValue(keyValue, "namespace", "table", tableMetadata); // 调用KeyUtils.parseKeyValue方法解析键值

    assertEquals(expected, actual); // 断言实际Key对象与预期Key对象相等
  }

  /** Tests creation of a key with BOOLEAN data type. */ // 测试创建BOOLEAN数据类型的键
  @Test // 标识这是一个测试方法
  void createKey_boolean_returnsKey() throws KeyParsingException { // 测试方法:验证创建BOOLEAN类型的键返回正确的Key对象
    String columnName = "booleanColumn"; // 定义列名
    String value = "true"; // 定义列值字符串
    ColumnInfo columnInfo = ColumnInfo.builder().columnName(columnName).build(); // 构建列信息对象
    Key expected = Key.newBuilder().add(BooleanColumn.of(columnName, true)).build(); // 构建预期的Key对象,包含BOOLEAN列,值为true
    Key actual = KeyUtils.createKey(DataType.BOOLEAN, columnInfo, value); // 调用KeyUtils.createKey方法创建键
    assertEquals(expected, actual); // 断言实际Key对象与预期Key对象相等
  }

  /** Tests creation of a key with INT data type. */ // 测试创建INT数据类型的键
  @Test // 标识这是一个测试方法
  void createKey_int_returnsKey() throws KeyParsingException { // 测试方法:验证创建INT类型的键返回正确的Key对象
    String columnName = "intColumn"; // 定义列名
    String value = "42"; // 定义列值字符串
    ColumnInfo columnInfo = ColumnInfo.builder().columnName(columnName).build(); // 构建列信息对象
    Key expected = Key.newBuilder().add(IntColumn.of(columnName, 42)).build(); // 构建预期的Key对象,包含INT列,值为42
    Key actual = KeyUtils.createKey(DataType.INT, columnInfo, value); // 调用KeyUtils.createKey方法创建键
    assertEquals(expected, actual); // 断言实际Key对象与预期Key对象相等
  }

  /** Tests creation of a key with BIGINT data type. */ // 测试创建BIGINT数据类型的键
  @Test // 标识这是一个测试方法
  void createKey_bigint_returnsKey() throws KeyParsingException { // 测试方法:验证创建BIGINT类型的键返回正确的Key对象
    String columnName = "bigintColumn"; // 定义列名
    String value = "123456789012345"; // 定义列值字符串,表示大整数
    ColumnInfo columnInfo = ColumnInfo.builder().columnName(columnName).build(); // 构建列信息对象
    Key expected = Key.newBuilder().add(BigIntColumn.of(columnName, 123456789012345L)).build(); // 构建预期的Key对象,包含BIGINT列,值为长整型
    Key actual = KeyUtils.createKey(DataType.BIGINT, columnInfo, value); // 调用KeyUtils.createKey方法创建键
    assertEquals(expected, actual); // 断言实际Key对象与预期Key对象相等
  }

  /** Tests creation of a key with FLOAT data type. */ // 测试创建FLOAT数据类型的键
  @Test // 标识这是一个测试方法
  void createKey_float_returnsKey() throws KeyParsingException { // 测试方法:验证创建FLOAT类型的键返回正确的Key对象
    String columnName = "floatColumn"; // 定义列名
    String value = "1.23"; // 定义列值字符串,表示浮点数
    ColumnInfo columnInfo = ColumnInfo.builder().columnName(columnName).build(); // 构建列信息对象
    Key expected = Key.newBuilder().add(FloatColumn.of(columnName, 1.23f)).build(); // 构建预期的Key对象,包含FLOAT列,值为1.23f
    Key actual = KeyUtils.createKey(DataType.FLOAT, columnInfo, value); // 调用KeyUtils.createKey方法创建键
    assertEquals(expected, actual); // 断言实际Key对象与预期Key对象相等
  }

  /** Tests creation of a key with DOUBLE data type. */ // 测试创建DOUBLE数据类型的键
  @Test // 标识这是一个测试方法
  void createKey_double_returnsKey() throws KeyParsingException { // 测试方法:验证创建DOUBLE类型的键返回正确的Key对象
    String columnName = "doubleColumn"; // 定义列名
    String value = "1.23"; // 定义列值字符串,表示双精度浮点数
    ColumnInfo columnInfo = ColumnInfo.builder().columnName(columnName).build(); // 构建列信息对象
    Key expected = Key.newBuilder().add(DoubleColumn.of(columnName, 1.23)).build(); // 构建预期的Key对象,包含DOUBLE列,值为1.23
    Key actual = KeyUtils.createKey(DataType.DOUBLE, columnInfo, value); // 调用KeyUtils.createKey方法创建键
    assertEquals(expected, actual); // 断言实际Key对象与预期Key对象相等
  }

  /** Tests creation of a key with TEXT data type. */ // 测试创建TEXT数据类型的键
  @Test // 标识这是一个测试方法
  void createKey_text_returnsKey() throws KeyParsingException { // 测试方法:验证创建TEXT类型的键返回正确的Key对象
    String columnName = "textColumn"; // 定义列名
    String value = "Hello, world!"; // 定义列值字符串,表示文本
    ColumnInfo columnInfo = ColumnInfo.builder().columnName(columnName).build(); // 构建列信息对象
    Key expected = Key.newBuilder().add(TextColumn.of(columnName, value)).build(); // 构建预期的Key对象,包含TEXT列,值为文本字符串
    Key actual = KeyUtils.createKey(DataType.TEXT, columnInfo, value); // 调用KeyUtils.createKey方法创建键
    assertEquals(expected, actual); // 断言实际Key对象与预期Key对象相等
  }

  /** Tests creation of a key with BLOB data type using Base64 encoded input. */ // 测试使用Base64编码输入创建BLOB数据类型的键
  @Test // 标识这是一个测试方法
  void createKey_blob_returnsKey() throws KeyParsingException { // 测试方法:验证创建BLOB类型的键返回正确的Key对象
    String columnName = "blobColumn"; // 定义列名
    ColumnInfo columnInfo = ColumnInfo.builder().columnName(columnName).build(); // 构建列信息对象
    String value = // 定义Base64编码的列值
        Base64.getEncoder().encodeToString("Hello, world!".getBytes(StandardCharsets.UTF_8)); // 将字符串转换为UTF-8字节数组,然后进行Base64编码
    Key expected = // 构建预期的Key对象
        Key.newBuilder() // 使用Key构建器
            .add(BlobColumn.of(columnName, "Hello, world!".getBytes(StandardCharsets.UTF_8))) // 添加Blob列,值为UTF-8字节数组
            .build(); // 构建Key对象
    Key actual = KeyUtils.createKey(DataType.BLOB, columnInfo, value); // 调用KeyUtils.createKey方法创建键
    assertEquals(expected, actual); // 断言实际Key对象与预期Key对象相等
  }

  /**
   * Tests that attempting to create a BLOB key with invalid Base64 input throws
   * KeyParsingException.
   */ // 测试当使用无效的Base64输入创建BLOB键时,应抛出KeyParsingException
  @Test // 标识这是一个测试方法
  void createKey_invalidBase64_throwsBase64Exception() { // 测试方法:验证当Base64输入无效时,createKey方法抛出KeyParsingException
    String columnName = "blobColumn"; // 定义列名
    String value = "invalidBase64"; // 定义无效的Base64字符串
    ColumnInfo columnInfo = ColumnInfo.builder().columnName(columnName).build(); // 构建列信息对象
    assertThrows( // 断言会抛出指定类型的异常
        KeyParsingException.class, () -> KeyUtils.createKey(DataType.BLOB, columnInfo, value)); // 执行会抛出异常的lambda表达式,传入无效Base64值
  }

  /** Tests that creating a clustering key from an empty set returns an empty Optional. */ // 测试从空集合创建聚类键时返回空的Optional
  @Test // 标识这是一个测试方法
  void createClusteringKeyFromSource_withEmptyClusteringKeySet_shouldReturnEmpty() { // 测试方法:验证当聚类键集合为空时,返回空的Optional
    Optional<Key> key = KeyUtils.createClusteringKeyFromSource(Collections.EMPTY_SET, null, null); // 调用KeyUtils.createClusteringKeyFromSource方法,传入空集合
    assertEquals(Optional.empty(), key); // 断言返回的Optional为空
  }

  /**
   * Tests creation of a clustering key from a valid set of clustering columns. Verifies that the
   * resulting key contains the expected INT and BOOLEAN values.
   */ // 测试从有效的聚类列集合创建聚类键,验证结果键包含预期的INT和BOOLEAN值
  @Test // 标识这是一个测试方法
  void createClusteringKeyFromSource_withValidClusteringKeySet_shouldReturnValidKey() { // 测试方法:验证从有效聚类键集合创建键返回正确的Key对象
    Set<String> clusterKeySet = new HashSet<>(); // 创建哈希集合用于存储聚类键列名
    clusterKeySet.add(UnitTestUtils.TEST_COLUMN_2_CK); // 添加测试列2(聚类键)到集合
    clusterKeySet.add(UnitTestUtils.TEST_COLUMN_3_CK); // 添加测试列3(聚类键)到集合
    Optional<Key> key = // 调用KeyUtils.createClusteringKeyFromSource方法创建聚类键
        KeyUtils.createClusteringKeyFromSource(clusterKeySet, dataTypeByColumnName, sourceRecord); // 传入聚类键集合、数据类型映射和源记录
    assertEquals( // 断证返回的Key对象的字符串表示与预期相等
        "Optional[Key{IntColumn{name=col2, value=2147483647, hasNullValue=false}, BooleanColumn{name=col3, value=true, hasNullValue=false}}]", // 预期的Key字符串,包含INT列和BOOLEAN列
        key.toString()); // 获取实际Key对象的字符串表示
  }

  /**
   * Tests that attempting to create a partition key with invalid data returns an empty Optional.
   */ // 测试当使用无效数据创建分区键时,返回空的Optional
  @Test // 标识这是一个测试方法
  void createPartitionKeyFromSource_withInvalidData_shouldReturnEmpty() { // 测试方法:验证当数据无效时,创建分区键返回空的Optional
    Set<String> partitionKeySet = new HashSet<>(); // 创建哈希集合用于存储分区键列名
    partitionKeySet.add("id1"); // 添加一个不存在的列名到集合
    Optional<Key> key = // 调用KeyUtils.createPartitionKeyFromSource方法创建分区键
        KeyUtils.createPartitionKeyFromSource(partitionKeySet, dataTypeByColumnName, sourceRecord); // 传入无效的分区键集合、数据类型映射和源记录
    assertEquals(Optional.empty(), key); // 断言返回的Optional为空
  }

  /**
   * Tests creation of a partition key from valid data. Verifies that the resulting key contains the
   * expected BIGINT value.
   */ // 测试从有效数据创建分区键,验证结果键包含预期的BIGINT值
  @Test // 标识这是一个测试方法
  void createPartitionKeyFromSource_withValidData_shouldReturnValidKey() { // 测试方法:验证从有效数据创建分区键返回正确的Key对象
    Set<String> partitionKeySet = new HashSet<>(); // 创建哈希集合用于存储分区键列名
    partitionKeySet.add(UnitTestUtils.TEST_COLUMN_1_PK); // 添加测试列1(分区键)到集合
    Optional<Key> key = // 调用KeyUtils.createPartitionKeyFromSource方法创建分区键
        KeyUtils.createPartitionKeyFromSource(partitionKeySet, dataTypeByColumnName, sourceRecord); // 传入有效的分区键集合、数据类型映射和源记录
    assertEquals( // 断证返回的Key对象的字符串表示与预期相等
        "Optional[Key{BigIntColumn{name=col1, value=9007199254740992, hasNullValue=false}}]", // 预期的Key字符串,包含BIGINT列
        key.toString()); // 获取实际Key对象的字符串表示
  }

  @Test // 标识这是一个测试方法
  void parseMultipleKeyValues_withValidColumns_ShouldReturnValidKey() // 测试方法:验证从多个有效列键值解析键返回正确的Key对象
      throws ColumnParsingException { // 声明可能抛出列解析异常
    String c1 = UnitTestUtils.TEST_COLUMN_2_CK; // 获取测试列2的列名
    ColumnKeyValue k1 = new ColumnKeyValue(c1, "1"); // 创建第一个列键值对象,列名为c1,值为"1"
    String c2 = UnitTestUtils.TEST_COLUMN_3_CK; // 获取测试列3的列名
    ColumnKeyValue k2 = new ColumnKeyValue(c2, "false"); // 创建第二个列键值对象,列名为c2,值为"false"
    List<ColumnKeyValue> columnKeyValueList = new ArrayList<>(); // 创建动态数组列表用于存储列键值
    columnKeyValueList.add(k1); // 添加第一个列键值到列表
    columnKeyValueList.add(k2); // 添加第二个列键值到列表
    Key key = // 调用KeyUtils.parseMultipleKeyValues方法解析多个键值
        KeyUtils.parseMultipleKeyValues( // 传入列键值列表和测试表元数据
            columnKeyValueList, UnitTestUtils.createTestTableMetadata()); // 创建测试表元数据
    assertEquals(c1, key.getColumnName(0)); // 断言Key对象的第一个列名与预期的c1相等
  }
} // KeyUtilsTest类结束