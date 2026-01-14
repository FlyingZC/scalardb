package com.scalar.db.api; // 分布式存储API包，包含ScalarDB的核心接口定义

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于编写测试断言

import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类，用于处理存储操作中的错误
import com.scalar.db.io.BigIntColumn; // 导入大整数列类型，用于表示64位整数值
import com.scalar.db.io.BlobColumn; // 导入二进制大对象列类型，用于存储二进制数据
import com.scalar.db.io.BooleanColumn; // 导入布尔列类型，用于存储true/false值
import com.scalar.db.io.Column; // 导入列基类，所有具体列类型的父类
import com.scalar.db.io.DataType; // 导入数据类型枚举，定义ScalarDB支持的所有数据类型
import com.scalar.db.io.DateColumn; // 导入日期列类型，用于存储不带时区的日期值
import com.scalar.db.io.DoubleColumn; // 导入双精度浮点列类型，用于存储64位浮点数
import com.scalar.db.io.FloatColumn; // 导入单精度浮点列类型，用于存储32位浮点数
import com.scalar.db.io.IntColumn; // 导入整数列类型，用于存储32位整数值
import com.scalar.db.io.Key; // 导入键类，用于表示分区键或聚簇键
import com.scalar.db.io.TextColumn; // 导入文本列类型，用于存储字符串值
import com.scalar.db.io.TimeColumn; // 导入时间列类型，用于存储不带日期的时间值
import com.scalar.db.io.TimestampColumn; // 导入时间戳列类型，用于存储不带时区的日期时间值
import com.scalar.db.io.TimestampTZColumn; // 导入带时区的时间戳列类型，用于存储带时区的日期时间值
import com.scalar.db.service.StorageFactory; // 导入存储工厂类，用于创建存储和管理员实例
import com.scalar.db.util.TestUtils; // 导入测试工具类，提供测试辅助方法
import java.time.LocalDate; // 导入本地日期类，用于表示不带时区的日期
import java.time.LocalDateTime; // 导入本地日期时间类，用于表示不带时区的日期时间
import java.time.LocalTime; // 导入本地时间类，用于表示不带时区的时间
import java.time.ZoneOffset; // 导入时区偏移类，用于表示UTC偏移量
import java.util.Collections; // 导入集合工具类，提供不可变集合等工具方法
import java.util.List; // 导入列表接口，表示有序集合
import java.util.Map; // 导入映射接口，表示键值对集合
import java.util.Optional; // 导入可选类，用于包装可能为null的值
import java.util.Properties; // 导入属性类，用于存储配置信息
import java.util.Random; // 导入随机数生成器类，用于生成随机测试数据
import java.util.TimeZone; // 导入时区类，用于表示时区信息
import javax.annotation.Nullable; // 导入可空注解，用于标记可能为null的参数或返回值
import org.assertj.core.util.Lists; // 导入AssertJ的列表工具类，提供列表创建和操作方法
import org.junit.jupiter.api.AfterAll; // 导入JUnit5的AfterAll注解，标记在所有测试方法之后执行的方法
import org.junit.jupiter.api.BeforeAll; // 导入JUnit5的BeforeAll注解，标记在所有测试方法之前执行的方法
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记在每个测试方法之前执行的方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.junit.jupiter.api.TestInstance; // 导入JUnit5的TestInstance注解，用于配置测试实例生命周期
import org.junit.jupiter.params.ParameterizedTest; // 导入JUnit5的参数化测试注解，用于运行带参数的测试
import org.junit.jupiter.params.provider.CsvSource; // 导入JUnit5的CSV源注解，用于从CSV文件或字符串提供测试参数
import org.slf4j.Logger; // 导入SLF4J日志接口，用于日志记录
import org.slf4j.LoggerFactory; // 导入SLF4J日志工厂类，用于创建日志记录器

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 设置测试实例生命周期为PER_CLASS，即所有测试方法共享同一个测试实例
public abstract class DistributedStorageColumnValueIntegrationTestBase { // 分布式存储列值集成测试基类，用于测试各种数据类型的存储和检索功能
  private static final Logger logger = // 日志记录器，用于输出测试过程中的日志信息
      LoggerFactory.getLogger(DistributedStorageColumnValueIntegrationTestBase.class); // 通过工厂类创建当前类的日志记录器实例

  private static final String TEST_NAME = "storage_col_val"; // 测试名称常量，用于标识当前的测试套件
  private static final String NAMESPACE = "int_test_" + TEST_NAME; // 命名空间常量，用于创建测试专用的命名空间
  protected static final String TABLE = "test_table"; // 表名常量，用于创建测试表
  protected static final String PARTITION_KEY = "pkey"; // 分区键列名常量，用于标识表的分区键
  protected static final String COL_NAME1 = "c1"; // 第一列列名常量，对应BOOLEAN类型
  protected static final String COL_NAME2 = "c2"; // 第二列列名常量，对应INT类型
  protected static final String COL_NAME3 = "c3"; // 第三列列名常量，对应BIGINT类型
  protected static final String COL_NAME4 = "c4"; // 第四列列名常量，对应FLOAT类型
  protected static final String COL_NAME5 = "c5"; // 第五列列名常量，对应DOUBLE类型
  protected static final String COL_NAME6 = "c6"; // 第六列列名常量，对应TEXT类型
  protected static final String COL_NAME7 = "c7"; // 第七列列名常量，对应BLOB类型
  protected static final String COL_NAME8 = "c8"; // 第八列列名常量，对应DATE类型
  protected static final String COL_NAME9 = "c9"; // 第九列列名常量，对应TIME类型
  protected static final String COL_NAME10 = "c10"; // 第十列列名常量，对应TIMESTAMPTZ类型
  protected static final String COL_NAME11 = "c11"; // 第十一列列名常量，对应TIMESTAMP类型（可选）

  private static final int ATTEMPT_COUNT = 50; // 尝试次数常量，用于随机值测试的迭代次数
  protected static final Random random = new Random(); // 随机数生成器，用于生成随机测试数据

  protected DistributedStorageAdmin admin; // 分布式存储管理员，用于创建和删除命名空间和表
  protected DistributedStorage storage; // 分布式存储实例，用于执行数据操作
  protected String namespace; // 命名空间变量，存储当前使用的命名空间名称

  private long seed; // 随机数种子，用于记录测试中使用的随机种子以便复现测试

  @BeforeAll // 在所有测试方法之前执行一次的初始化方法
  public void beforeAll() throws Exception { // 测试套件初始化方法，负责创建存储管理员、命名空间、表和存储实例
    initialize(TEST_NAME); // 调用子类实现的初始化方法，进行特定的初始化配置
    StorageFactory factory = StorageFactory.create(getProperties(TEST_NAME)); // 根据测试属性创建存储工厂实例
    admin = factory.getStorageAdmin(); // 从工厂获取存储管理员实例，用于管理数据库结构
    namespace = getNamespace(); // 获取当前测试使用的命名空间名称
    createTable(); // 创建测试表，包含所有需要测试的数据类型列
    storage = factory.getStorage(); // 从工厂获取存储实例，用于执行数据操作
    seed = System.currentTimeMillis(); // 使用当前时间戳作为随机数种子
    System.out.println("The seed used in the column value integration test is " + seed); // 输出随机种子信息，便于测试失败时复现
  }

  protected void initialize(String testName) throws Exception {} // 初始化方法，由子类覆盖以实现特定的初始化逻辑

  protected abstract Properties getProperties(String testName); // 抽象方法，由子类实现以返回测试所需的配置属性

  protected String getNamespace() { // 获取命名空间名称的方法
    return NAMESPACE; // 返回默认的命名空间名称
  }

  private void createTable() throws ExecutionException { // 创建测试表的方法，定义表结构并创建
    Map<String, String> options = getCreationOptions(); // 获取创建表的选项配置
    admin.createNamespace(namespace, true, options); // 创建命名空间，如果已存在则忽略
    TableMetadata.Builder metadata = // 创建表元数据构建器，用于定义表结构
        TableMetadata.newBuilder() // 开始构建表元数据
            .addColumn(PARTITION_KEY, DataType.INT) // 添加分区键列，数据类型为INT
            .addColumn(COL_NAME1, DataType.BOOLEAN) // 添加第一列，数据类型为BOOLEAN
            .addColumn(COL_NAME2, DataType.INT) // 添加第二列，数据类型为INT
            .addColumn(COL_NAME3, DataType.BIGINT) // 添加第三列，数据类型为BIGINT
            .addColumn(COL_NAME4, DataType.FLOAT) // 添加第四列，数据类型为FLOAT
            .addColumn(COL_NAME5, DataType.DOUBLE) // 添加第五列，数据类型为DOUBLE
            .addColumn(COL_NAME6, DataType.TEXT) // 添加第六列，数据类型为TEXT
            .addColumn(COL_NAME7, DataType.BLOB) // 添加第七列，数据类型为BLOB
            .addColumn(COL_NAME8, DataType.DATE) // 添加第八列，数据类型为DATE
            .addColumn(COL_NAME9, DataType.TIME) // 添加第九列，数据类型为TIME
            .addColumn(COL_NAME10, DataType.TIMESTAMPTZ) // 添加第十列，数据类型为TIMESTAMPTZ
            .addPartitionKey(PARTITION_KEY); // 设置分区键
    if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
      metadata.addColumn(COL_NAME11, DataType.TIMESTAMP); // 如果支持，添加第十一列，数据类型为TIMESTAMP
    }
    admin.createTable(namespace, TABLE, metadata.build(), true, options); // 创建表，如果已存在则忽略
  }

  protected Map<String, String> getCreationOptions() { // 获取创建表选项的方法
    return Collections.emptyMap(); // 返回空的选项映射，子类可以覆盖以提供自定义选项
  }

  @BeforeEach // 在每个测试方法之前执行的方法
  public void setUp() throws Exception { // 测试方法前置设置，清空表数据以确保测试独立性
    admin.truncateTable(namespace, TABLE); // 截断表，删除所有数据但保留表结构
  }

  @AfterAll // 在所有测试方法之后执行一次的清理方法
  public void afterAll() throws Exception { // 测试套件清理方法，负责删除表、命名空间和关闭资源
    try { // 尝试执行清理操作
      dropTable(); // 删除测试表
    } catch (Exception e) { // 捕获删除表时可能出现的异常
      logger.warn("Failed to drop table", e); // 记录警告日志，不影响后续清理操作
    }

    try { // 尝试关闭存储管理员
      if (admin != null) { // 检查管理员实例是否不为null
        admin.close(); // 关闭存储管理员，释放资源
      }
    } catch (Exception e) { // 捕获关闭管理员时可能出现的异常
      logger.warn("Failed to close admin", e); // 记录警告日志
    }

    try { // 尝试关闭存储实例
      if (storage != null) { // 检查存储实例是否不为null
        storage.close(); // 关闭存储实例，释放资源
      }
    } catch (Exception e) { // 捕获关闭存储时可能出现的异常
      logger.warn("Failed to close storage", e); // 记录警告日志
    }
  }

  private void dropTable() throws ExecutionException { // 删除测试表的方法
    admin.dropTable(namespace, TABLE); // 删除测试表
    admin.dropNamespace(namespace); // 删除命名空间
  }

  @Test // 标记为测试方法
  public void put_WithRandomValues_ShouldPutCorrectly() throws ExecutionException { // 测试使用随机值插入数据的功能
    random.setSeed(seed); // 使用记录的种子重置随机数生成器，确保测试可复现

    for (int i = 0; i < ATTEMPT_COUNT; i++) { // 循环执行指定次数的测试
      // Arrange // 准备测试数据
      IntColumn partitionKeyValue = // 生成分区键的随机整数值
          (IntColumn) getColumnWithRandomValue(random, PARTITION_KEY, DataType.INT); // 调用工具方法生成随机INT列
      BooleanColumn col1Value = // 生成第一列的随机布尔值
          (BooleanColumn) getColumnWithRandomValue(random, COL_NAME1, DataType.BOOLEAN); // 调用工具方法生成随机BOOLEAN列
      IntColumn col2Value = (IntColumn) getColumnWithRandomValue(random, COL_NAME2, DataType.INT); // 生成第二列的随机整数值
      BigIntColumn col3Value = // 生成第三列的随机大整数值
          (BigIntColumn) getColumnWithRandomValue(random, COL_NAME3, DataType.BIGINT); // 调用工具方法生成随机BIGINT列
      FloatColumn col4Value = // 生成第四列的随机单精度浮点值
          (FloatColumn) getColumnWithRandomValue(random, COL_NAME4, DataType.FLOAT); // 调用工具方法生成随机FLOAT列
      DoubleColumn col5Value = // 生成第五列的随机双精度浮点值
          (DoubleColumn) getColumnWithRandomValue(random, COL_NAME5, DataType.DOUBLE); // 调用工具方法生成随机DOUBLE列
      TextColumn col6Value = // 生成第六列的随机文本值
          (TextColumn) getColumnWithRandomValue(random, COL_NAME6, DataType.TEXT); // 调用工具方法生成随机TEXT列
      BlobColumn col7Value = // 生成第七列的随机二进制大对象值
          (BlobColumn) getColumnWithRandomValue(random, COL_NAME7, DataType.BLOB); // 调用工具方法生成随机BLOB列
      DateColumn col8Value = // 生成第八列的随机日期值
          (DateColumn) getColumnWithRandomValue(random, COL_NAME8, DataType.DATE); // 调用工具方法生成随机DATE列
      TimeColumn col9Value = // 生成第九列的随机时间值
          (TimeColumn) getColumnWithRandomValue(random, COL_NAME9, DataType.TIME); // 调用工具方法生成随机TIME列
      TimestampTZColumn column10Value = // 生成第十列的随机带时区时间戳值
          (TimestampTZColumn) getColumnWithRandomValue(random, COL_NAME10, DataType.TIMESTAMPTZ); // 调用工具方法生成随机TIMESTAMPTZ列
      TimestampColumn column11Value = null; // 初始化第十一列为null
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        column11Value = // 生成第十一列的随机时间戳值
            (TimestampColumn) getColumnWithRandomValue(random, COL_NAME11, DataType.TIMESTAMP); // 调用工具方法生成随机TIMESTAMP列
      }
      PutBuilder.Buildable put = // 创建Put操作构建器
          Put.newBuilder() // 开始构建Put操作
              .namespace(namespace) // 设置命名空间
              .table(TABLE) // 设置表名
              .partitionKey(Key.newBuilder().add(partitionKeyValue).build()) // 设置分区键
              .value(col1Value) // 添加第一列的值
              .value(col2Value) // 添加第二列的值
              .value(col3Value) // 添加第三列的值
              .value(col4Value) // 添加第四列的值
              .value(col5Value) // 添加第五列的值
              .value(col6Value) // 添加第六列的值
              .value(col7Value) // 添加第七列的值
              .value(col8Value) // 添加第八列的值
              .value(col9Value) // 添加第九列的值
              .value(column10Value); // 添加第十列的值
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        put.value(column11Value); // 如果支持，添加第十一列的值
      }
      // Act // 执行插入操作
      storage.put(put.build()); // 调用存储实例的put方法插入数据

      // Assert // 验证插入结果
      assertResult( // 调用断言方法验证结果
          partitionKeyValue, // 传入分区键值
          col1Value, // 传入第一列的值
          col2Value, // 传入第二列的值
          col3Value, // 传入第三列的值
          col4Value, // 传入第四列的值
          col5Value, // 传入第五列的值
          col6Value, // 传入第六列的值
          col7Value, // 传入第七列的值
          col8Value, // 传入第八列的值
          col9Value, // 传入第九列的值
          column10Value, // 传入第十列的值
          column11Value); // 传入第十一列的值
    }
  }

  @Test // 标记为测试方法
  public void put_WithMaxValues_ShouldPutCorrectly() throws ExecutionException { // 测试使用最大值插入数据的功能
    // Arrange // 准备测试数据
    IntColumn partitionKeyValue = (IntColumn) getColumnWithMaxValue(PARTITION_KEY, DataType.INT); // 生成分区键的最大整数值
    BooleanColumn col1Value = (BooleanColumn) getColumnWithMaxValue(COL_NAME1, DataType.BOOLEAN); // 生成第一列的最大布尔值
    IntColumn col2Value = (IntColumn) getColumnWithMaxValue(COL_NAME2, DataType.INT); // 生成第二列的最大整数值
    BigIntColumn col3Value = (BigIntColumn) getColumnWithMaxValue(COL_NAME3, DataType.BIGINT); // 生成第三列的最大大整数值
    FloatColumn col4Value = (FloatColumn) getColumnWithMaxValue(COL_NAME4, DataType.FLOAT); // 生成第四列的最大单精度浮点值
    DoubleColumn col5Value = (DoubleColumn) getColumnWithMaxValue(COL_NAME5, DataType.DOUBLE); // 生成第五列的最大双精度浮点值
    TextColumn col6Value = (TextColumn) getColumnWithMaxValue(COL_NAME6, DataType.TEXT); // 生成第六列的最大文本值
    BlobColumn col7Value = (BlobColumn) getColumnWithMaxValue(COL_NAME7, DataType.BLOB); // 生成第七列的最大二进制大对象值
    DateColumn col8Value = (DateColumn) getColumnWithMaxValue(COL_NAME8, DataType.DATE); // 生成第八列的最大日期值
    TimeColumn col9Value = (TimeColumn) getColumnWithMaxValue(COL_NAME9, DataType.TIME); // 生成第九列的最大时间值
    TimestampTZColumn col10Value = // 生成第十列的最大带时区时间戳值
        (TimestampTZColumn) getColumnWithMaxValue(COL_NAME10, DataType.TIMESTAMPTZ); // 调用工具方法生成最大TIMESTAMPTZ列
    TimestampColumn column11Value = null; // 初始化第十一列为null
    if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
      column11Value = (TimestampColumn) getColumnWithMaxValue(COL_NAME11, DataType.TIMESTAMP); // 生成第十一列的最大时间戳值
    }

    PutBuilder.Buildable put = // 创建Put操作构建器
        Put.newBuilder() // 开始构建Put操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.newBuilder().add(partitionKeyValue).build()) // 设置分区键
            .value(col1Value) // 添加第一列的值
            .value(col2Value) // 添加第二列的值
            .value(col3Value) // 添加第三列的值
            .value(col4Value) // 添加第四列的值
            .value(col5Value) // 添加第五列的值
            .value(col6Value) // 添加第六列的值
            .value(col7Value) // 添加第七列的值
            .value(col8Value) // 添加第八列的值
            .value(col9Value) // 添加第九列的值
            .value(col10Value); // 添加第十列的值
    if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
      put.value(column11Value); // 如果支持，添加第十一列的值
    }
    // Act // 执行插入操作
    storage.put(put.build()); // 调用存储实例的put方法插入数据

    // Assert // 验证插入结果
    assertResult( // 调用断言方法验证结果
        partitionKeyValue, // 传入分区键值
        col1Value, // 传入第一列的值
        col2Value, // 传入第二列的值
        col3Value, // 传入第三列的值
        col4Value, // 传入第四列的值
        col5Value, // 传入第五列的值
        col6Value, // 传入第六列的值
        col7Value, // 传入第七列的值
        col8Value, // 传入第八列的值
        col9Value, // 传入第九列的值
        col10Value, // 传入第十列的值
        column11Value); // 传入第十一列的值
  }

  @Test // 标记为测试方法
  public void put_WithMinValues_ShouldPutCorrectly() throws ExecutionException { // 测试使用最小值插入数据的功能
    // Arrange // 准备测试数据
    IntColumn partitionKeyValue = (IntColumn) getColumnWithMinValue(PARTITION_KEY, DataType.INT); // 生成分区键的最小整数值
    BooleanColumn col1Value = (BooleanColumn) getColumnWithMinValue(COL_NAME1, DataType.BOOLEAN); // 生成第一列的最小布尔值
    IntColumn col2Value = (IntColumn) getColumnWithMinValue(COL_NAME2, DataType.INT); // 生成第二列的最小整数值
    BigIntColumn col3Value = (BigIntColumn) getColumnWithMinValue(COL_NAME3, DataType.BIGINT); // 生成第三列的最小大整数值
    FloatColumn col4Value = (FloatColumn) getColumnWithMinValue(COL_NAME4, DataType.FLOAT); // 生成第四列的最小单精度浮点值
    DoubleColumn col5Value = (DoubleColumn) getColumnWithMinValue(COL_NAME5, DataType.DOUBLE); // 生成第五列的最小双精度浮点值
    TextColumn col6Value = (TextColumn) getColumnWithMinValue(COL_NAME6, DataType.TEXT); // 生成第六列的最小文本值
    BlobColumn col7Value = (BlobColumn) getColumnWithMinValue(COL_NAME7, DataType.BLOB); // 生成第七列的最小二进制大对象值
    DateColumn col8Value = (DateColumn) getColumnWithMinValue(COL_NAME8, DataType.DATE); // 生成第八列的最小日期值
    TimeColumn col9Value = (TimeColumn) getColumnWithMinValue(COL_NAME9, DataType.TIME); // 生成第九列的最小时间值
    TimestampTZColumn col10Value = // 生成第十列的最小带时区时间戳值
        (TimestampTZColumn) getColumnWithMinValue(COL_NAME10, DataType.TIMESTAMPTZ); // 调用工具方法生成最小TIMESTAMPTZ列
    TimestampColumn column11Value = null; // 初始化第十一列为null
    if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
      column11Value = (TimestampColumn) getColumnWithMinValue(COL_NAME11, DataType.TIMESTAMP); // 生成第十一列的最小时间戳值
    }

    PutBuilder.Buildable put = // 创建Put操作构建器
        Put.newBuilder() // 开始构建Put操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.newBuilder().add(partitionKeyValue).build()) // 设置分区键
            .value(col1Value) // 添加第一列的值
            .value(col2Value) // 添加第二列的值
            .value(col3Value) // 添加第三列的值
            .value(col4Value) // 添加第四列的值
            .value(col5Value) // 添加第五列的值
            .value(col6Value) // 添加第六列的值
            .value(col7Value) // 添加第七列的值
            .value(col8Value) // 添加第八列的值
            .value(col9Value) // 添加第九列的值
            .value(col10Value); // 添加第十列的值
    if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
      put.value(column11Value); // 如果支持，添加第十一列的值
    }
    // Act // 执行插入操作
    storage.put(put.build()); // 调用存储实例的put方法插入数据

    // Assert // 验证插入结果
    assertResult( // 调用断言方法验证结果
        partitionKeyValue, // 传入分区键值
        col1Value, // 传入第一列的值
        col2Value, // 传入第二列的值
        col3Value, // 传入第三列的值
        col4Value, // 传入第四列的值
        col5Value, // 传入第五列的值
        col6Value, // 传入第六列的值
        col7Value, // 传入第七列的值
        col8Value, // 传入第八列的值
        col9Value, // 传入第九列的值
        col10Value, // 传入第十列的值
        column11Value); // 传入第十一列的值
  }

  @Test // 标记为测试方法
  public void put_WithNullValues_ShouldPutCorrectly() throws ExecutionException { // 测试使用null值插入数据的功能
    // Arrange // 准备测试数据
    IntColumn partitionKeyValue = IntColumn.of(PARTITION_KEY, 1); // 创建分区键列，值为1
    BooleanColumn col1Value = BooleanColumn.ofNull(COL_NAME1); // 创建第一列的null布尔值
    IntColumn col2Value = IntColumn.ofNull(COL_NAME2); // 创建第二列的null整数值
    BigIntColumn col3Value = BigIntColumn.ofNull(COL_NAME3); // 创建第三列的null大整数值
    FloatColumn col4Value = FloatColumn.ofNull(COL_NAME4); // 创建第四列的null单精度浮点值
    DoubleColumn col5Value = DoubleColumn.ofNull(COL_NAME5); // 创建第五列的null双精度浮点值
    TextColumn col6Value = TextColumn.ofNull(COL_NAME6); // 创建第六列的null文本值
    BlobColumn col7Value = BlobColumn.ofNull(COL_NAME7); // 创建第七列的null二进制大对象值
    DateColumn col8Value = DateColumn.ofNull(COL_NAME8); // 创建第八列的null日期值
    TimeColumn col9Value = TimeColumn.ofNull(COL_NAME9); // 创建第九列的null时间值
    TimestampTZColumn col10Value = TimestampTZColumn.ofNull(COL_NAME10); // 创建第十列的null带时区时间戳值
    TimestampColumn col11Value = null; // 初始化第十一列为null
    if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
      col11Value = TimestampColumn.ofNull(COL_NAME11); // 创建第十一列的null时间戳值
    }

    PutBuilder.Buildable put = // 创建Put操作构建器
        Put.newBuilder() // 开始构建Put操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.newBuilder().add(partitionKeyValue).build()) // 设置分区键
            .value(col1Value) // 添加第一列的null值
            .value(col2Value) // 添加第二列的null值
            .value(col3Value) // 添加第三列的null值
            .value(col4Value) // 添加第四列的null值
            .value(col5Value) // 添加第五列的null值
            .value(col6Value) // 添加第六列的null值
            .value(col7Value) // 添加第七列的null值
            .value(col8Value) // 添加第八列的null值
            .value(col9Value) // 添加第九列的null值
            .value(col10Value); // 添加第十列的null值
    if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
      put.value(col11Value); // 如果支持，添加第十一列的null值
    }
    // Act // 执行插入操作
    storage.put(put.build()); // 调用存储实例的put方法插入数据

    // Assert // 验证插入结果
    assertResult( // 调用断言方法验证结果
        partitionKeyValue, // 传入分区键值
        col1Value, // 传入第一列的null值
        col2Value, // 传入第二列的null值
        col3Value, // 传入第三列的null值
        col4Value, // 传入第四列的null值
        col5Value, // 传入第五列的null值
        col6Value, // 传入第六列的null值
        col7Value, // 传入第七列的null值
        col8Value, // 传入第八列的null值
        col9Value, // 传入第九列的null值
        col10Value, // 传入第十列的null值
        col11Value); // 传入第十一列的null值
  }

  @Test // 标记为测试方法
  public void put_WithNullValues_AfterPuttingRandomValues_ShouldPutCorrectly() // 测试先插入随机值再插入null值的功能
      throws ExecutionException {
    // Arrange // 准备测试数据
    IntColumn partitionKeyValue = IntColumn.of(PARTITION_KEY, 1); // 创建分区键列，值为1
    BooleanColumn col1Value = BooleanColumn.ofNull(COL_NAME1); // 创建第一列的null布尔值
    IntColumn col2Value = IntColumn.ofNull(COL_NAME2); // 创建第二列的null整数值
    BigIntColumn col3Value = BigIntColumn.ofNull(COL_NAME3); // 创建第三列的null大整数值
    FloatColumn col4Value = FloatColumn.ofNull(COL_NAME4); // 创建第四列的null单精度浮点值
    DoubleColumn col5Value = DoubleColumn.ofNull(COL_NAME5); // 创建第五列的null双精度浮点值
    TextColumn col6Value = TextColumn.ofNull(COL_NAME6); // 创建第六列的null文本值
    BlobColumn col7Value = BlobColumn.ofNull(COL_NAME7); // 创建第七列的null二进制大对象值
    DateColumn col8Value = DateColumn.ofNull(COL_NAME8); // 创建第八列的null日期值
    TimeColumn col9Value = TimeColumn.ofNull(COL_NAME9); // 创建第九列的null时间值
    TimestampTZColumn col10Value = TimestampTZColumn.ofNull(COL_NAME10); // 创建第十列的null带时区时间戳值
    TimestampColumn col11Value = null; // 初始化第十一列为null
    if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
      col11Value = TimestampColumn.ofNull(COL_NAME11); // 创建第十一列的null时间戳值
    }

    PutBuilder.Buildable putForRandomValues = // 创建用于插入随机值的Put操作构建器
        Put.newBuilder() // 开始构建Put操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.newBuilder().add(partitionKeyValue).build()) // 设置分区键
            .value(getColumnWithRandomValue(random, COL_NAME1, DataType.BOOLEAN)) // 添加第一列的随机值
            .value(getColumnWithRandomValue(random, COL_NAME2, DataType.INT)) // 添加第二列的随机值
            .value(getColumnWithRandomValue(random, COL_NAME3, DataType.BIGINT)) // 添加第三列的随机值
            .value(getColumnWithRandomValue(random, COL_NAME4, DataType.FLOAT)) // 添加第四列的随机值
            .value(getColumnWithRandomValue(random, COL_NAME5, DataType.DOUBLE)) // 添加第五列的随机值
            .value(getColumnWithRandomValue(random, COL_NAME6, DataType.TEXT)) // 添加第六列的随机值
            .value(getColumnWithRandomValue(random, COL_NAME7, DataType.BLOB)) // 添加第七列的随机值
            .value(getColumnWithRandomValue(random, COL_NAME8, DataType.DATE)) // 添加第八列的随机值
            .value(getColumnWithRandomValue(random, COL_NAME9, DataType.TIME)) // 添加第九列的随机值
            .value(getColumnWithRandomValue(random, COL_NAME10, DataType.TIMESTAMPTZ)); // 添加第十列的随机值
    if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
      putForRandomValues.value(getColumnWithRandomValue(random, COL_NAME11, DataType.TIMESTAMP)); // 如果支持，添加第十一列的随机值
    }
    PutBuilder.Buildable putForNullValues = // 创建用于插入null值的Put操作构建器
        Put.newBuilder() // 开始构建Put操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.newBuilder().add(partitionKeyValue).build()) // 设置分区键
            .value(col1Value) // 添加第一列的null值
            .value(col2Value) // 添加第二列的null值
            .value(col3Value) // 添加第三列的null值
            .value(col4Value) // 添加第四列的null值
            .value(col5Value) // 添加第五列的null值
            .value(col6Value) // 添加第六列的null值
            .value(col7Value) // 添加第七列的null值
            .value(col8Value) // 添加第八列的null值
            .value(col9Value) // 添加第九列的null值
            .value(col10Value); // 添加第十列的null值
    if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
      putForNullValues.value(col11Value); // 如果支持，添加第十一列的null值
    }

    // Act // 执行插入操作
    storage.put(putForRandomValues.build()); // 先插入随机值
    storage.put(putForNullValues.build()); // 再插入null值，覆盖之前的值

    // Assert // 验证插入结果
    assertResult( // 调用断言方法验证结果
        partitionKeyValue, // 传入分区键值
        col1Value, // 传入第一列的null值
        col2Value, // 传入第二列的null值
        col3Value, // 传入第三列的null值
        col4Value, // 传入第四列的null值
        col5Value, // 传入第五列的null值
        col6Value, // 传入第六列的null值
        col7Value, // 传入第七列的null值
        col8Value, // 传入第八列的null值
        col9Value, // 传入第九列的null值
        col10Value, // 传入第十列的null值
        col11Value); // 传入第十一列的null值
  }

  @Test // 标记为测试方法
  public void put_WithoutValues_ShouldPutCorrectly() throws ExecutionException { // 测试不提供值列插入数据的功能
    // Arrange // 准备测试数据
    IntColumn partitionKeyValue = IntColumn.of(PARTITION_KEY, 1); // 创建分区键列，值为1
    BooleanColumn col1Value = BooleanColumn.ofNull(COL_NAME1); // 创建第一列的null布尔值（期望值）
    IntColumn col2Value = IntColumn.ofNull(COL_NAME2); // 创建第二列的null整数值（期望值）
    BigIntColumn col3Value = BigIntColumn.ofNull(COL_NAME3); // 创建第三列的null大整数值（期望值）
    FloatColumn col4Value = FloatColumn.ofNull(COL_NAME4); // 创建第四列的null单精度浮点值（期望值）
    DoubleColumn col5Value = DoubleColumn.ofNull(COL_NAME5); // 创建第五列的null双精度浮点值（期望值）
    TextColumn col6Value = TextColumn.ofNull(COL_NAME6); // 创建第六列的null文本值（期望值）
    BlobColumn col7Value = BlobColumn.ofNull(COL_NAME7); // 创建第七列的null二进制大对象值（期望值）
    DateColumn col8Value = DateColumn.ofNull(COL_NAME8); // 创建第八列的null日期值（期望值）
    TimeColumn col9Value = TimeColumn.ofNull(COL_NAME9); // 创建第九列的null时间值（期望值）
    TimestampTZColumn col10Value = TimestampTZColumn.ofNull(COL_NAME10); // 创建第十列的null带时区时间戳值（期望值）
    TimestampColumn col11Value = null; // 初始化第十一列为null（期望值）
    if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
      col11Value = TimestampColumn.ofNull(COL_NAME11); // 创建第十一列的null时间戳值（期望值）
    }

    Put put = // 创建Put操作
        Put.newBuilder() // 开始构建Put操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.newBuilder().add(partitionKeyValue).build()) // 设置分区键
            .build(); // 构建Put操作，不添加任何值列

    // Act // 执行插入操作
    storage.put(put); // 调用存储实例的put方法插入数据

    // Assert // 验证插入结果
    assertResult( // 调用断言方法验证结果
        partitionKeyValue, // 传入分区键值
        col1Value, // 传入第一列的期望null值
        col2Value, // 传入第二列的期望null值
        col3Value, // 传入第三列的期望null值
        col4Value, // 传入第四列的期望null值
        col5Value, // 传入第五列的期望null值
        col6Value, // 传入第六列的期望null值
        col7Value, // 传入第七列的期望null值
        col8Value, // 传入第八列的期望null值
        col9Value, // 传入第九列的期望null值
        col10Value, // 传入第十列的期望null值
        col11Value); // 传入第十一列的期望null值
  }

  @Test // 标记为测试方法
  public void // 测试在儒略历到格里高利历转换期间的日期插入功能
      put_WithProblematicDateBecauseOfJulianToGregorianCalendarTransition_ShouldPutCorrectly()
          throws ExecutionException {
    // This test only targets the DATE, TIMESTAMP and TIMESTAMPTZ types // 此测试仅针对DATE、TIMESTAMP和TIMESTAMPTZ类型
    //
    // The interval of dates below can be problematic because they mark the transition from the // 以下日期间隔可能有问题，因为它们标志着从儒略历到格里高利历的转换
    // Julian to the Gregorian calendar. // 儒略历到格里高利历的转换
    // For dates before the introduction of the Gregorian Calendar in October 15th, 1582. The JDBC // 对于1582年10月15日格里高利历引入之前的日期，JDBC
    // driver and Java internal time representation differs which can cause time adjustment issues // 驱动程序和Java内部时间表示不同，可能导致时间调整问题
    // depending on the way a DATE, TIMESTAMP or TIMESTAMPTZ is inserted into the database. // 取决于将DATE、TIMESTAMP或TIMESTAMPTZ插入数据库的方式

    // Arrange // 准备测试数据
    LocalDate start = LocalDate.of(1582, 10, 4); // 设置开始日期为1582年10月4日（儒略历最后一天）
    LocalDate end = LocalDate.of(1582, 10, 16); // 设置结束日期为1582年10月16日（格里高利历转换后）

    for (LocalDate problematicDate = start; // 遍历从开始日期到结束日期的每一天
        problematicDate.isBefore(end); // 当当前日期早于结束日期时继续循环
        problematicDate = problematicDate.plusDays(1)) { // 日期递增一天
      IntColumn partitionKeyValue = IntColumn.of(PARTITION_KEY, problematicDate.getDayOfMonth()); // 使用日期的日作为分区键值
      BooleanColumn col1Value = BooleanColumn.ofNull(COL_NAME1); // 创建第一列的null布尔值
      IntColumn col2Value = IntColumn.ofNull(COL_NAME2); // 创建第二列的null整数值
      BigIntColumn col3Value = BigIntColumn.ofNull(COL_NAME3); // 创建第三列的null大整数值
      FloatColumn col4Value = FloatColumn.ofNull(COL_NAME4); // 创建第四列的null单精度浮点值
      DoubleColumn col5Value = DoubleColumn.ofNull(COL_NAME5); // 创建第五列的null双精度浮点值
      TextColumn col6Value = TextColumn.ofNull(COL_NAME6); // 创建第六列的null文本值
      BlobColumn col7Value = BlobColumn.ofNull(COL_NAME7); // 创建第七列的null二进制大对象值
      DateColumn col8Value = DateColumn.of(COL_NAME8, problematicDate); // 创建第八列的日期值，使用当前问题日期
      TimeColumn col9Value = TimeColumn.ofNull(COL_NAME9); // 创建第九列的null时间值
      TimestampTZColumn col10Value = // 创建第十列的带时区时间戳值
          TimestampTZColumn.of( // 创建带时区的时间戳列
              COL_NAME10, // 列名
              LocalDateTime.of(problematicDate, LocalTime.MAX) // 使用问题日期和最大时间创建本地日期时间
                  .withNano(123_000_000) // 设置纳秒值为123毫秒
                  .toInstant(ZoneOffset.UTC)); // 转换为UTC时区的Instant
      TimestampColumn column11Value = null; // 初始化第十一列为null
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        column11Value = // 创建第十一列的时间戳值
            TimestampColumn.of( // 创建时间戳列
                COL_NAME11, // 列名
                LocalDateTime.of(problematicDate, LocalTime.MAX).withNano(123_000_000)); // 使用问题日期和最大时间创建本地日期时间，设置纳秒值为123毫秒
      }

      PutBuilder.Buildable put = // 创建Put操作构建器
          Put.newBuilder() // 开始构建Put操作
              .namespace(namespace) // 设置命名空间
              .table(TABLE) // 设置表名
              .partitionKey(Key.newBuilder().add(partitionKeyValue).build()) // 设置分区键
              .value(col1Value) // 添加第一列的null值
              .value(col2Value) // 添加第二列的null值
              .value(col3Value) // 添加第三列的null值
              .value(col4Value) // 添加第四列的null值
              .value(col5Value) // 添加第五列的null值
              .value(col6Value) // 添加第六列的null值
              .value(col7Value) // 添加第七列的null值
              .value(col8Value) // 添加第八列的日期值
              .value(col9Value) // 添加第九列的null值
              .value(col10Value); // 添加第十列的带时区时间戳值
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        put.value(column11Value); // 如果支持，添加第十一列的时间戳值
      }
      // Act // 执行插入操作
      storage.put(put.build()); // 调用存储实例的put方法插入数据

      // Assert // 验证插入结果
      assertResult( // 调用断言方法验证结果
          partitionKeyValue, // 传入分区键值
          col1Value, // 传入第一列的null值
          col2Value, // 传入第二列的null值
          col3Value, // 传入第三列的null值
          col4Value, // 传入第四列的null值
          col5Value, // 传入第五列的null值
          col6Value, // 传入第六列的null值
          col7Value, // 传入第七列的null值
          col8Value, // 传入第八列的日期值
          col9Value, // 传入第九列的null值
          col10Value, // 传入第十列的带时区时间戳值
          column11Value); // 传入第十一列的时间戳值
    }
  }

  @ParameterizedTest // 标记为参数化测试方法
  @CsvSource({"-2,11", "11,11"}) // 使用CSV源提供测试参数，格式为"插入时区,读取时区"
  public void put_forTimeRelatedTypesWithVariousJvmTimezone_ShouldPutCorrectly( // 测试在不同JVM时区下插入和读取时间相关类型的功能
      int insertTimeZone, int readTimeZone) throws ExecutionException { // 参数：插入时区偏移和读取时区偏移
    TimeZone originalDefaultTimezone = TimeZone.getDefault(); // 保存原始的JVM默认时区
    try { // 尝试执行测试
      // Different time zones between the insert client, read client and server can // 插入客户端、读取客户端和服务器之间的不同时区可能导致问题
      // cause issue where the time can be offset. Such issues were observed for MySQL and MariaDB. // 可能导致时间偏移的问题。在MySQL和MariaDB中观察到此类问题。
      //
      // Ideally we would run this test by setting the server time zone in additions to the insert // 理想情况下，我们应该通过设置服务器时区以及插入和读取客户端时区来运行此测试
      // and read client timezone. But setting the server time zone is complicated and the server is // 但设置服务器时区很复杂，服务器很可能运行在日本时区（UTC+9）、UTC或美国本土时区（UTC-8到UTC-5）
      // likely running on the Japan timezone (UTC+9), UTC or a US mainland timezone(UTC-8 to
      // UTC-5).
      // So we use UTC-2 or UTC+11 timezones for the client, that corresponds respectively to // 因此我们为客户端使用UTC-2或UTC+11时区，分别对应大西洋中部和太平洋的时区
      // timezone // 时区
      // in the middle of the Atlantic Ocean and the Pacific Ocean, which should never align on the // 这些时区应该永远不会与服务器的时区对齐
      // server timezone.

      // Arrange // 准备测试数据
      // Set JVM default time zone for inserting // 设置JVM默认时区用于插入
      TimeZone.setDefault(TimeZone.getTimeZone(ZoneOffset.ofHours(insertTimeZone))); // 设置JVM默认时区为插入时区

      LocalDate anyDate = LocalDate.of(2000, 5, 6); // 创建任意日期2000年5月6日
      LocalTime anyTime = LocalTime.of(12, 13, 14, 123_456_000); // 创建任意时间12:13:14.123456
      IntColumn partitionKeyValue = IntColumn.of(PARTITION_KEY, 1); // 创建分区键列，值为1
      BooleanColumn col1Value = BooleanColumn.ofNull(COL_NAME1); // 创建第一列的null布尔值
      IntColumn col2Value = IntColumn.ofNull(COL_NAME2); // 创建第二列的null整数值
      BigIntColumn col3Value = BigIntColumn.ofNull(COL_NAME3); // 创建第三列的null大整数值
      FloatColumn col4Value = FloatColumn.ofNull(COL_NAME4); // 创建第四列的null单精度浮点值
      DoubleColumn col5Value = DoubleColumn.ofNull(COL_NAME5); // 创建第五列的null双精度浮点值
      TextColumn col6Value = TextColumn.ofNull(COL_NAME6); // 创建第六列的null文本值
      BlobColumn col7Value = BlobColumn.ofNull(COL_NAME7); // 创建第七列的null二进制大对象值
      DateColumn col8Value = DateColumn.of(COL_NAME8, anyDate); // 创建第八列的日期值，使用任意日期
      TimeColumn col9Value = TimeColumn.of(COL_NAME9, anyTime); // 创建第九列的时间值，使用任意时间
      TimestampTZColumn col10Value = // 创建第十列的带时区时间戳值
          TimestampTZColumn.of( // 创建带时区的时间戳列
              COL_NAME10, // 列名
              LocalDateTime.of(anyDate, anyTime).withNano(123_000_000).toInstant(ZoneOffset.UTC)); // 使用任意日期和时间创建本地日期时间，设置纳秒值为123毫秒，转换为UTC时区的Instant
      TimestampColumn column11Value = null; // 初始化第十一列为null
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        column11Value = // 创建第十一列的时间戳值
            TimestampColumn.of( // 创建时间戳列
                COL_NAME11, // 列名
                LocalDateTime.of(anyDate, anyTime).withNano(123_000_000)); // 使用任意日期和时间创建本地日期时间，设置纳秒值为123毫秒
      }

      PutBuilder.Buildable put = // 创建Put操作构建器
          Put.newBuilder() // 开始构建Put操作
              .namespace(namespace) // 设置命名空间
              .table(TABLE) // 设置表名
              .partitionKey(Key.newBuilder().add(partitionKeyValue).build()) // 设置分区键
              .value(col1Value) // 添加第一列的null值
              .value(col2Value) // 添加第二列的null值
              .value(col3Value) // 添加第三列的null值
              .value(col4Value) // 添加第四列的null值
              .value(col5Value) // 添加第五列的null值
              .value(col6Value) // 添加第六列的null值
              .value(col7Value) // 添加第七列的null值
              .value(col8Value) // 添加第八列的日期值
              .value(col9Value) // 添加第九列的时间值
              .value(col10Value); // 添加第十列的带时区时间戳值
      if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
        put.value(column11Value); // 如果支持，添加第十一列的时间戳值
      }
      // Act // 执行插入操作
      storage.put(put.build()); // 调用存储实例的put方法插入数据

      // Assert // 验证插入结果
      // Set JVM default time zone for reading // 设置JVM默认时区用于读取
      TimeZone.setDefault(TimeZone.getTimeZone(ZoneOffset.ofHours(readTimeZone))); // 设置JVM默认时区为读取时区

      assertResult( // 调用断言方法验证结果
          partitionKeyValue, // 传入分区键值
          col1Value, // 传入第一列的null值
          col2Value, // 传入第二列的null值
          col3Value, // 传入第三列的null值
          col4Value, // 传入第四列的null值
          col5Value, // 传入第五列的null值
          col6Value, // 传入第六列的null值
          col7Value, // 传入第七列的null值
          col8Value, // 传入第八列的日期值
          col9Value, // 传入第九列的时间值
          col10Value, // 传入第十列的带时区时间戳值
          column11Value); // 传入第十一列的时间戳值
    } finally { // 无论测试成功或失败都执行
      // Reset JVM default time zone to the original value // 将JVM默认时区重置为原始值
      TimeZone.setDefault(originalDefaultTimezone); // 恢复原始的JVM默认时区
    }
  }

  protected void assertResult( // 断言结果方法，用于验证从数据库读取的数据与预期值一致
      IntColumn partitionKeyValue, // 参数：预期的分区键值
      BooleanColumn col1Value, // 参数：预期的第一列值
      IntColumn col2Value, // 参数：预期的第二列值
      BigIntColumn col3Value, // 参数：预期的第三列值
      FloatColumn col4Value, // 参数：预期的第四列值
      DoubleColumn col5Value, // 参数：预期的第五列值
      TextColumn col6Value, // 参数：预期的第六列值
      BlobColumn col7Value, // 参数：预期的第七列值
      DateColumn col8Value, // 参数：预期的第八列值
      TimeColumn col9Value, // 参数：预期的第九列值
      TimestampTZColumn col10Value, // 参数：预期的第十列值
      @Nullable TimestampColumn col11Value) // 参数：预期的第十一列值（可能为null）
      throws ExecutionException { // 可能抛出执行异常
    assert (isTimestampTypeSupported() == (col11Value != null)); // 断言：TIMESTAMP类型支持状态与col11Value是否为null一致

    Optional<Result> actualOpt = // 执行Get操作并获取可选结果
        storage.get( // 调用存储实例的get方法
            Get.newBuilder() // 开始构建Get操作
                .namespace(namespace) // 设置命名空间
                .table(TABLE) // 设置表名
                .partitionKey( // 设置分区键
                    Key.ofInt(partitionKeyValue.getName(), partitionKeyValue.getIntValue())) // 使用分区键名称和值创建Int类型的Key
                .build()); // 构建Get操作

    assertThat(actualOpt).isPresent(); // 断言：结果存在（不为空）
    Result actual = actualOpt.get(); // 从Optional中获取实际的Result对象

    assertThat(actual.contains(PARTITION_KEY)).isTrue(); // 断言：结果包含分区键列
    assertThat(actual.getColumns().get(PARTITION_KEY)).isEqualTo(partitionKeyValue); // 断言：分区键列的值等于预期值
    assertThat(actual.contains(COL_NAME1)).isTrue(); // 断言：结果包含第一列
    assertThat(actual.getColumns().get(COL_NAME1)).isEqualTo(col1Value); // 断言：第一列的值等于预期值
    assertThat(actual.contains(COL_NAME2)).isTrue(); // 断言：结果包含第二列
    assertThat(actual.getColumns().get(COL_NAME2)).isEqualTo(col2Value); // 断言：第二列的值等于预期值
    assertThat(actual.contains(COL_NAME3)).isTrue(); // 断言：结果包含第三列
    assertThat(actual.getColumns().get(COL_NAME3)).isEqualTo(col3Value); // 断言：第三列的值等于预期值
    assertThat(actual.contains(COL_NAME4)).isTrue(); // 断言：结果包含第四列
    assertThat(actual.getColumns().get(COL_NAME4)).isEqualTo(col4Value); // 断言：第四列的值等于预期值
    assertThat(actual.contains(COL_NAME5)).isTrue(); // 断言：结果包含第五列
    assertThat(actual.getColumns().get(COL_NAME5)).isEqualTo(col5Value); // 断言：第五列的值等于预期值
    assertThat(actual.contains(COL_NAME6)).isTrue(); // 断言：结果包含第六列
    assertThat(actual.getColumns().get(COL_NAME6)).isEqualTo(col6Value); // 断言：第六列的值等于预期值
    assertThat(actual.contains(COL_NAME7)).isTrue(); // 断言：结果包含第七列
    assertThat(actual.getColumns().get(COL_NAME7)).isEqualTo(col7Value); // 断言：第七列的值等于预期值
    assertThat(actual.contains(COL_NAME8)).isTrue(); // 断言：结果包含第八列
    assertThat(actual.getColumns().get(COL_NAME8)).isEqualTo(col8Value); // 断言：第八列的值等于预期值
    assertThat(actual.contains(COL_NAME9)).isTrue(); // 断言：结果包含第九列
    assertThat(actual.getColumns().get(COL_NAME9)).isEqualTo(col9Value); // 断言：第九列的值等于预期值
    assertThat(actual.contains(COL_NAME10)).isTrue(); // 断言：结果包含第十列
    assertThat(actual.getColumns().get(COL_NAME10)).isEqualTo(col10Value); // 断言：第十列的值等于预期值
    if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
      assertThat(actual.contains(COL_NAME11)).isTrue(); // 断言：结果包含第十一列
      assertThat(actual.getColumns().get(COL_NAME11)).isEqualTo(col11Value); // 断言：第十一列的值等于预期值
    }
    List<String> expectedColumnNames = // 创建预期的列名列表
        Lists.newArrayList( // 使用AssertJ的Lists工具创建ArrayList
            PARTITION_KEY, // 添加分区键列名
            COL_NAME1, // 添加第一列列名
            COL_NAME2, // 添加第二列列名
            COL_NAME3, // 添加第三列列名
            COL_NAME4, // 添加第四列列名
            COL_NAME5, // 添加第五列列名
            COL_NAME6, // 添加第六列列名
            COL_NAME7, // 添加第七列列名
            COL_NAME8, // 添加第八列列名
            COL_NAME9, // 添加第九列列名
            COL_NAME10); // 添加第十列列名
    if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
      expectedColumnNames.add(COL_NAME11); // 如果支持，添加第十一列列名
    }
    assertThat(actual.getContainedColumnNames()) // 断言：实际包含的列名列表
        .containsExactlyInAnyOrder(expectedColumnNames.toArray(new String[0])); // 包含预期的所有列名，顺序不限

    assertThat(actual.contains(PARTITION_KEY)).isTrue(); // 断言：结果包含分区键列
    assertThat(actual.isNull(PARTITION_KEY)).isFalse(); // 断言：分区键列不为null
    assertThat(actual.getInt(PARTITION_KEY)).isEqualTo(partitionKeyValue.getIntValue()); // 断言：分区键列的整数值等于预期值
    assertThat(actual.getAsObject(PARTITION_KEY)).isEqualTo(partitionKeyValue.getIntValue()); // 断言：分区键列的对象值等于预期值

    assertThat(actual.contains(COL_NAME1)).isTrue(); // 断言：结果包含第一列
    assertThat(actual.isNull(COL_NAME1)).isEqualTo(col1Value.hasNullValue()); // 断言：第一列的null状态等于预期值
    assertThat(actual.getBoolean(COL_NAME1)).isEqualTo(col1Value.getBooleanValue()); // 断言：第一列的布尔值等于预期值
    assertThat(actual.getAsObject(COL_NAME1)) // 断言：第一列的对象值等于预期值
        .isEqualTo(col1Value.hasNullValue() ? null : col1Value.getBooleanValue()); // 如果预期值为null则断言为null，否则断言为布尔值

    assertThat(actual.contains(COL_NAME2)).isTrue(); // 断言：结果包含第二列
    assertThat(actual.isNull(COL_NAME2)).isEqualTo(col2Value.hasNullValue()); // 断言：第二列的null状态等于预期值
    assertThat(actual.getInt(COL_NAME2)).isEqualTo(col2Value.getIntValue()); // 断言：第二列的整数值等于预期值
    assertThat(actual.getAsObject(COL_NAME2)) // 断言：第二列的对象值等于预期值
        .isEqualTo(col2Value.hasNullValue() ? null : col2Value.getIntValue()); // 如果预期值为null则断言为null，否则断言为整数值

    assertThat(actual.contains(COL_NAME3)).isTrue(); // 断言：结果包含第三列
    assertThat(actual.isNull(COL_NAME3)).isEqualTo(col3Value.hasNullValue()); // 断言：第三列的null状态等于预期值
    assertThat(actual.getBigInt(COL_NAME3)).isEqualTo(col3Value.getBigIntValue()); // 断言：第三列的大整数值等于预期值
    assertThat(actual.getAsObject(COL_NAME3)) // 断言：第三列的对象值等于预期值
        .isEqualTo(col3Value.hasNullValue() ? null : col3Value.getBigIntValue()); // 如果预期值为null则断言为null，否则断言为大整数值

    assertThat(actual.contains(COL_NAME4)).isTrue(); // 断言：结果包含第四列
    assertThat(actual.isNull(COL_NAME4)).isEqualTo(col4Value.hasNullValue()); // 断言：第四列的null状态等于预期值
    assertThat(actual.getFloat(COL_NAME4)).isEqualTo(col4Value.getFloatValue()); // 断言：第四列的单精度浮点值等于预期值
    assertThat(actual.getAsObject(COL_NAME4)) // 断言：第四列的对象值等于预期值
        .isEqualTo(col4Value.hasNullValue() ? null : col4Value.getFloatValue()); // 如果预期值为null则断言为null，否则断言为单精度浮点值

    assertThat(actual.contains(COL_NAME5)).isTrue(); // 断言：结果包含第五列
    assertThat(actual.isNull(COL_NAME5)).isEqualTo(col5Value.hasNullValue()); // 断言：第五列的null状态等于预期值
    assertThat(actual.getDouble(COL_NAME5)).isEqualTo(col5Value.getDoubleValue()); // 断言：第五列的双精度浮点值等于预期值
    assertThat(actual.getAsObject(COL_NAME5)) // 断言：第五列的对象值等于预期值
        .isEqualTo(col5Value.hasNullValue() ? null : col5Value.getDoubleValue()); // 如果预期值为null则断言为null，否则断言为双精度浮点值

    assertThat(actual.contains(COL_NAME6)).isTrue(); // 断言：结果包含第六列
    assertThat(actual.isNull(COL_NAME6)).isEqualTo(col6Value.hasNullValue()); // 断言：第六列的null状态等于预期值
    assertThat(actual.getText(COL_NAME6)).isEqualTo(col6Value.getTextValue()); // 断言：第六列的文本值等于预期值
    assertThat(actual.getAsObject(COL_NAME6)).isEqualTo(col6Value.getTextValue()); // 断言：第六列的对象值等于预期值

    assertThat(actual.contains(COL_NAME7)).isTrue(); // 断言：结果包含第七列
    assertThat(actual.isNull(COL_NAME7)).isEqualTo(col7Value.hasNullValue()); // 断言：第七列的null状态等于预期值
    assertThat(actual.getBlob(COL_NAME7)).isEqualTo(col7Value.getBlobValue()); // 断言：第七列的二进制大对象值等于预期值
    assertThat(actual.getBlobAsByteBuffer(COL_NAME7)).isEqualTo(col7Value.getBlobValue()); // 断言：第七列的ByteBuffer值等于预期值
    assertThat(actual.getBlobAsBytes(COL_NAME7)).isEqualTo(col7Value.getBlobValueAsBytes()); // 断言：第七列的字节数组值等于预期值
    assertThat(actual.getAsObject(COL_NAME7)).isEqualTo(col7Value.getBlobValueAsByteBuffer()); // 断言：第七列的对象值等于预期值

    assertThat(actual.contains(COL_NAME8)).isTrue(); // 断言：结果包含第八列
    assertThat(actual.isNull(COL_NAME8)).isEqualTo(col8Value.hasNullValue()); // 断言：第八列的null状态等于预期值
    assertThat(actual.getDate(COL_NAME8)).isEqualTo(col8Value.getDateValue()); // 断言：第八列的日期值等于预期值
    assertThat(actual.getAsObject(COL_NAME8)).isEqualTo(col8Value.getDateValue()); // 断言：第八列的对象值等于预期值

    assertThat(actual.contains(COL_NAME9)).isTrue(); // 断言：结果包含第九列
    assertThat(actual.isNull(COL_NAME9)).isEqualTo(col9Value.hasNullValue()); // 断言：第九列的null状态等于预期值
    assertThat(actual.getTime(COL_NAME9)).isEqualTo(col9Value.getTimeValue()); // 断言：第九列的时间值等于预期值
    assertThat(actual.getAsObject(COL_NAME9)).isEqualTo(col9Value.getTimeValue()); // 断言：第九列的对象值等于预期值

    assertThat(actual.contains(COL_NAME10)).isTrue(); // 断言：结果包含第十列
    assertThat(actual.isNull(COL_NAME10)).isEqualTo(col10Value.hasNullValue()); // 断言：第十列的null状态等于预期值
    assertThat(actual.getTimestampTZ(COL_NAME10)).isEqualTo(col10Value.getTimestampTZValue()); // 断言：第十列的带时区时间戳值等于预期值
    assertThat(actual.getAsObject(COL_NAME10)).isEqualTo(col10Value.getTimestampTZValue()); // 断言：第十列的对象值等于预期值

    if (isTimestampTypeSupported()) { // 检查是否支持TIMESTAMP类型
      assertThat(actual.contains(COL_NAME11)).isTrue(); // 断言：结果包含第十一列
      assertThat(actual.isNull(COL_NAME11)).isEqualTo(col11Value.hasNullValue()); // 断言：第十一列的null状态等于预期值
      assertThat(actual.getTimestamp(COL_NAME11)).isEqualTo(col11Value.getTimestampValue()); // 断言：第十一列的时间戳值等于预期值
      assertThat(actual.getAsObject(COL_NAME11)).isEqualTo(col11Value.getTimestampValue()); // 断言：第十一列的对象值等于预期值
    }
  }

  protected Column<?> getColumnWithRandomValue( // 获取具有随机值的列的方法
      Random random, String columnName, DataType dataType) { // 参数：随机数生成器、列名、数据类型
    return TestUtils.getColumnWithRandomValue(random, columnName, dataType, true); // 调用TestUtils工具方法生成随机值列，true表示允许null值
  }

  protected Column<?> getColumnWithMinValue(String columnName, DataType dataType) { // 获取具有最小值的列的方法
    return TestUtils.getColumnWithMinValue(columnName, dataType, true); // 调用TestUtils工具方法生成最小值列，true表示允许null值
  }

  protected Column<?> getColumnWithMaxValue(String columnName, DataType dataType) { // 获取具有最大值的列的方法
    return TestUtils.getColumnWithMaxValue(columnName, dataType); // 调用TestUtils工具方法生成最大值列
  }

  protected boolean isTimestampTypeSupported() { // 检查是否支持TIMESTAMP类型的方法
    return true; // 默认返回true，子类可以覆盖以返回false
  }
}