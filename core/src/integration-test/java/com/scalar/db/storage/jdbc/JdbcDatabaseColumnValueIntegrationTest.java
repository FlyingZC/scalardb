package com.scalar.db.storage.jdbc;

import static org.assertj.core.api.Assertions.assertThat;

import com.scalar.db.api.DistributedStorageColumnValueIntegrationTestBase;
import com.scalar.db.api.Get;
import com.scalar.db.api.Put;
import com.scalar.db.api.PutBuilder;
import com.scalar.db.api.Result;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.BigIntColumn;
import com.scalar.db.io.BlobColumn;
import com.scalar.db.io.BooleanColumn;
import com.scalar.db.io.Column;
import com.scalar.db.io.DataType;
import com.scalar.db.io.DateColumn;
import com.scalar.db.io.DoubleColumn;
import com.scalar.db.io.FloatColumn;
import com.scalar.db.io.IntColumn;
import com.scalar.db.io.Key;
import com.scalar.db.io.TextColumn;
import com.scalar.db.io.TimeColumn;
import com.scalar.db.io.TimestampColumn;
import com.scalar.db.io.TimestampTZColumn;
import com.scalar.db.util.TestUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Properties;
import java.util.Random;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

public class JdbcDatabaseColumnValueIntegrationTest
    extends DistributedStorageColumnValueIntegrationTestBase { // JDBC数据库列值集成测试类，继承自分布式存储列值集成测试基类，用于测试各种数据库引擎对不同数据类型的列值处理能力

  private RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略对象，用于根据不同的数据库类型执行特定的数据库操作和优化

  @Override
  protected Properties getProperties(String testName) { // 获取测试配置属性，重写父类方法，初始化JDBC环境并创建对应的数据库引擎策略
    Properties properties = JdbcEnv.getProperties(testName); // 从JDBC环境获取指定测试名称的配置属性
    JdbcConfig config = new JdbcConfig(new DatabaseConfig(properties)); // 使用配置属性创建JDBC配置对象
    rdbEngine = RdbEngineFactory.create(config); // 根据JDBC配置创建对应的数据库引擎策略实例
    return properties; // 返回配置属性供后续测试使用
  }

  @Override
  protected Column<?> getColumnWithRandomValue(
      Random random, String columnName, DataType dataType) { // 获取具有随机值的列，重写父类方法以处理Oracle等特定数据库的特殊要求
    if (JdbcTestUtils.isOracle(rdbEngine)) { // 如果当前数据库引擎是Oracle，需要进行特殊处理
      if (dataType == DataType.DOUBLE) { // 对于DOUBLE类型数据，使用Oracle特定的随机值生成方法
        return JdbcTestUtils.getRandomOracleDoubleValue(random, columnName); // 返回Oracle兼容的随机DOUBLE值
      }
      // don't allow empty value since Oracle treats empty value as NULL // 不允许空值，因为Oracle将空值视为NULL
      return TestUtils.getColumnWithRandomValue(random, columnName, dataType, false); // 生成不允许空值的随机列值
    }
    return super.getColumnWithRandomValue(random, columnName, dataType); // 对于非Oracle数据库，调用父类的默认方法
  }

  @Override
  protected Column<?> getColumnWithMinValue(String columnName, DataType dataType) { // 获取具有最小值的列，重写父类方法以处理Oracle和DB2等特定数据库的特殊要求
    if (JdbcTestUtils.isOracle(rdbEngine)) { // 如果当前数据库引擎是Oracle，需要进行特殊处理
      if (dataType == DataType.DOUBLE) { // 对于DOUBLE类型数据，使用Oracle特定的最小值生成方法
        return JdbcTestUtils.getMinOracleDoubleValue(columnName); // 返回Oracle兼容的DOUBLE最小值
      }
      // don't allow empty value since Oracle treats empty value as NULL // 不允许空值，因为Oracle将空值视为NULL
      return TestUtils.getColumnWithMinValue(columnName, dataType, false); // 生成不允许空值的最小列值
    }
    if (JdbcTestUtils.isDb2(rdbEngine)) { // 如果当前数据库引擎是DB2，需要进行特殊处理
      if (dataType == DataType.FLOAT) { // 对于FLOAT类型数据，使用DB2特定的最小值生成方法
        return JdbcTestUtils.getMinDb2FloatValue(columnName); // 返回DB2兼容的FLOAT最小值
      }
      if (dataType == DataType.DOUBLE) { // 对于DOUBLE类型数据，使用DB2特定的最小值生成方法
        return JdbcTestUtils.getMinDb2DoubleValue(columnName); // 返回DB2兼容的DOUBLE最小值
      }
    }
    return super.getColumnWithMinValue(columnName, dataType); // 对于非Oracle和DB2数据库，调用父类的默认方法
  }

  @Override
  protected Column<?> getColumnWithMaxValue(String columnName, DataType dataType) { // 获取具有最大值的列，重写父类方法以处理Oracle和SQL Server等特定数据库的特殊要求
    if (JdbcTestUtils.isOracle(rdbEngine)) { // 如果当前数据库引擎是Oracle，需要进行特殊处理
      if (dataType == DataType.DOUBLE) { // 对于DOUBLE类型数据，使用Oracle特定的最大值生成方法
        return JdbcTestUtils.getMaxOracleDoubleValue(columnName); // 返回Oracle兼容的DOUBLE最大值
      }
    }
    if (JdbcTestUtils.isSqlServer(rdbEngine)) { // 如果当前数据库引擎是SQL Server，需要进行特殊处理
      if (dataType == DataType.TEXT) { // 对于TEXT类型数据，使用SQL Server特定的最大值生成方法
        return JdbcTestUtils.getMaxSqlServerTextValue(columnName); // 返回SQL Server兼容的TEXT最大值
      }
    }
    return super.getColumnWithMaxValue(columnName, dataType); // 对于非Oracle和SQL Server数据库，调用父类的默认方法
  }
  // TODO: Expand this test to cover all supported storages, not just Oracle/DB2.
  // This test verifies that large BLOB data can be inserted and retrieved correctly.
  // Currently, it is limited to Oracle and DB2 due to known differences in BLOB handling,
  // potential resource constraints, or lack of support for large BLOBs in other engines.
  // Before enabling for other storages, investigate their BLOB size limits and behavior,
  // and ensure the test does not cause failures or excessive resource usage.
  @EnabledIf("isDb2OrOracle") // 仅在数据库为DB2或Oracle时启用此测试
  @ParameterizedTest() // 参数化测试，使用provideBlobSizes方法提供的参数
  @MethodSource("provideBlobSizes") // 指定参数源方法
  public void put_largeBlobData_ShouldWorkCorrectly(int blobSize, String humanReadableBlobSize)
      throws ExecutionException { // 测试插入大型BLOB数据是否正常工作，参数为BLOB大小和可读的BLOB大小描述
    String tableName = TABLE + "_large_single_blob"; // 构造测试表名，用于存储大型单个BLOB数据
    try { // 使用try-finally确保测试后清理表
      // Arrange // 准备测试数据和环境
      TableMetadata.Builder metadata = // 创建表元数据构建器
          TableMetadata.newBuilder()
              .addColumn(COL_NAME1, DataType.INT) // 添加INT类型的列作为分区键
              .addColumn(COL_NAME2, DataType.BLOB) // 添加BLOB类型的列用于存储二进制数据
              .addPartitionKey(COL_NAME1); // 设置分区键为第一列

      admin.createTable(namespace, tableName, metadata.build(), true, getCreationOptions()); // 创建测试表，如果已存在则覆盖
      byte[] blobData = createLargeBlob(blobSize); // 创建指定大小的BLOB数据
      Put put = // 构建Put操作对象
          Put.newBuilder()
              .namespace(namespace) // 设置命名空间
              .table(tableName) // 设置表名
              .partitionKey(Key.ofInt(COL_NAME1, 1)) // 设置分区键值为1
              .blobValue(COL_NAME2, blobData) // 设置BLOB列的值
              .build(); // 构建Put对象

      // Act // 执行测试操作
      storage.put(put); // 执行Put操作，将BLOB数据插入数据库

      // Assert // 验证测试结果
      Optional<Result> optionalResult = // 获取查询结果
          storage.get(
              Get.newBuilder()
                  .namespace(namespace) // 设置命名空间
                  .table(tableName) // 设置表名
                  .partitionKey(Key.ofInt(COL_NAME1, 1)) // 设置分区键值为1
                  .build()); // 构建Get对象
      assertThat(optionalResult).isPresent(); // 验证查询结果存在
      Result result = optionalResult.get(); // 获取结果对象
      assertThat(result.getColumns().get(COL_NAME2).getBlobValueAsBytes()).isEqualTo(blobData); // 验证BLOB数据与原始数据一致
    } finally { // 确保无论测试是否成功都执行清理
      admin.dropTable(namespace, tableName, true); // 删除测试表
    }
  }

  Stream<Arguments> provideBlobSizes() { // 提供BLOB大小参数，用于参数化测试
    List<Arguments> args = new ArrayList<>(); // 创建参数列表
    if (isOracle()) { // 如果是Oracle数据库
      // As explained in // 如下所述
      // `com.scalar.db.storage.jdbc.RdbEngineOracle.bindBlobColumnToPreparedStatement()`, // 在RdbEngineOracle的bindBlobColumnToPreparedStatement方法中解释
      // handing a BLOB size bigger than 32,766 bytes requires a workaround so we particularly test // 处理大于32766字节的BLOB大小需要变通方案，所以我们特别测试
      // values around it. // 围绕这个临界值的BLOB大小
      args.add(Arguments.of(32_766, "32.766 KB")); // 添加32766字节的测试参数
      args.add(Arguments.of(32_767, "32.767 KB")); // 添加32767字节的测试参数，测试临界值
    }
    args.add(Arguments.of(100_000_000, "100 MB")); // 添加100MB的大BLOB测试参数
    return args.stream(); // 返回参数流
  }

  @EnabledIf("isOracle") // 仅在数据库为Oracle时启用此测试
  @Test
  public void put_largeBlobData_WithMultipleBlobColumnsShouldWorkCorrectly()
      throws ExecutionException { // 测试插入包含多个BLOB列的大型数据是否正常工作
    String tableName = TABLE + "_large_multiples_blob"; // 构造测试表名，用于存储多个大型BLOB列
    try { // 使用try-finally确保测试后清理表
      // Arrange // 准备测试数据和环境
      TableMetadata.Builder metadata = // 创建表元数据构建器
          TableMetadata.newBuilder()
              .addColumn(COL_NAME1, DataType.INT) // 添加INT类型的列作为分区键
              .addColumn(COL_NAME2, DataType.BLOB) // 添加第一个BLOB类型的列
              .addColumn(COL_NAME3, DataType.BLOB) // 添加第二个BLOB类型的列
              .addPartitionKey(COL_NAME1); // 设置分区键为第一列

      admin.createTable(namespace, tableName, metadata.build(), true, getCreationOptions()); // 创建测试表，如果已存在则覆盖
      byte[] blobDataCol2 = createLargeBlob(32_766); // 创建32766字节大小的BLOB数据用于第二列
      byte[] blobDataCol3 = createLargeBlob(5000); // 创建5000字节大小的BLOB数据用于第三列
      Put put = // 构建Put操作对象
          Put.newBuilder()
              .namespace(namespace) // 设置命名空间
              .table(tableName) // 设置表名
              .partitionKey(Key.ofInt(COL_NAME1, 1)) // 设置分区键值为1
              .blobValue(COL_NAME2, blobDataCol2) // 设置第二列的BLOB值
              .blobValue(COL_NAME3, blobDataCol3) // 设置第三列的BLOB值
              .build(); // 构建Put对象

      // Act // 执行测试操作
      storage.put(put); // 执行Put操作，将多个BLOB列的数据插入数据库

      // Assert // 验证测试结果
      Optional<Result> optionalResult = // 获取查询结果
          storage.get(
              Get.newBuilder()
                  .namespace(namespace) // 设置命名空间
                  .table(tableName) // 设置表名
                  .partitionKey(Key.ofInt(COL_NAME1, 1)) // 设置分区键值为1
                  .build()); // 构建Get对象
      assertThat(optionalResult).isPresent(); // 验证查询结果存在
      Result result = optionalResult.get(); // 获取结果对象
      assertThat(result.getColumns().get(COL_NAME2).getBlobValueAsBytes()).isEqualTo(blobDataCol2); // 验证第二列BLOB数据与原始数据一致
      assertThat(result.getColumns().get(COL_NAME3).getBlobValueAsBytes()).isEqualTo(blobDataCol3); // 验证第三列BLOB数据与原始数据一致
    } finally { // 确保无论测试是否成功都执行清理
      admin.dropTable(namespace, tableName, true); // 删除测试表
    }
  }

  @EnabledIf("isOracle") // 仅在数据库为Oracle时启用此测试
  @Test
  public void put_largeBlobData_WithAllColumnsTypesShouldWorkCorrectly() throws ExecutionException { // 测试插入包含所有列类型（包括大型BLOB）的数据是否正常工作
    // Arrange // 准备测试数据和环境
    IntColumn partitionKeyValue = (IntColumn) getColumnWithMaxValue(PARTITION_KEY, DataType.INT); // 获取分区键的最大INT值
    BooleanColumn col1Value = (BooleanColumn) getColumnWithMaxValue(COL_NAME1, DataType.BOOLEAN); // 获取第一列的最大BOOLEAN值
    IntColumn col2Value = (IntColumn) getColumnWithMaxValue(COL_NAME2, DataType.INT); // 获取第二列的最大INT值
    BigIntColumn col3Value = (BigIntColumn) getColumnWithMaxValue(COL_NAME3, DataType.BIGINT); // 获取第三列的最大BIGINT值
    FloatColumn col4Value = (FloatColumn) getColumnWithMaxValue(COL_NAME4, DataType.FLOAT); // 获取第四列的最大FLOAT值
    DoubleColumn col5Value = (DoubleColumn) getColumnWithMaxValue(COL_NAME5, DataType.DOUBLE); // 获取第五列的最大DOUBLE值
    TextColumn col6Value = (TextColumn) getColumnWithMaxValue(COL_NAME6, DataType.TEXT); // 获取第六列的最大TEXT值
    BlobColumn col7Value = BlobColumn.of(COL_NAME7, createLargeBlob(32_766)); // 创建第七列的大型BLOB值，大小为32766字节
    DateColumn col8Value = (DateColumn) getColumnWithMaxValue(COL_NAME8, DataType.DATE); // 获取第八列的最大DATE值
    TimeColumn col9Value = (TimeColumn) getColumnWithMaxValue(COL_NAME9, DataType.TIME); // 获取第九列的最大TIME值
    TimestampTZColumn col10Value = // 获取第十列的最大TIMESTAMPTZ值
        (TimestampTZColumn) getColumnWithMaxValue(COL_NAME10, DataType.TIMESTAMPTZ);
    TimestampColumn column11Value = null; // 初始化第十一列的TIMESTAMP值为null
    if (isTimestampTypeSupported()) { // 如果数据库支持TIMESTAMP类型
      column11Value = (TimestampColumn) getColumnWithMaxValue(COL_NAME11, DataType.TIMESTAMP); // 获取第十一列的最大TIMESTAMP值
    }

    PutBuilder.Buildable put = // 构建Put操作对象
        Put.newBuilder()
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.newBuilder().add(partitionKeyValue).build()) // 设置分区键
            .value(col1Value) // 设置第一列的值
            .value(col2Value) // 设置第二列的值
            .value(col3Value) // 设置第三列的值
            .value(col4Value) // 设置第四列的值
            .value(col5Value) // 设置第五列的值
            .value(col6Value) // 设置第六列的值
            .value(col7Value) // 设置第七列的BLOB值
            .value(col8Value) // 设置第八列的值
            .value(col9Value) // 设置第九列的值
            .value(col10Value); // 设置第十列的值
    if (isTimestampTypeSupported()) { // 如果数据库支持TIMESTAMP类型
      put.value(column11Value); // 设置第十一列的值
    }
    // Act // 执行测试操作
    storage.put(put.build()); // 执行Put操作，将所有列的数据插入数据库

    // Assert // 验证测试结果
    assertResult( // 验证结果与预期值一致
        partitionKeyValue, // 验证分区键值
        col1Value, // 验证第一列值
        col2Value, // 验证第二列值
        col3Value, // 验证第三列值
        col4Value, // 验证第四列值
        col5Value, // 验证第五列值
        col6Value, // 验证第六列值
        col7Value, // 验证第七列BLOB值
        col8Value, // 验证第八列值
        col9Value, // 验证第九列值
        col10Value, // 验证第十列值
        column11Value); // 验证第十一列值
  }

  private byte[] createLargeBlob(int size) { // 创建指定大小的大型BLOB字节数组，用于测试大容量二进制数据处理
    byte[] blob = new byte[size]; // 创建指定大小的字节数组
    random.nextBytes(blob); // 使用随机数生成器填充字节数组
    return blob; // 返回填充了随机数据的BLOB字节数组
  }

  @SuppressWarnings("unused") // 抑制未使用警告，该方法被测试框架通过反射调用
  private boolean isDb2OrOracle() { // 判断当前数据库是否为DB2或Oracle，用于条件性启用测试
    return JdbcEnv.isOracle() || JdbcEnv.isDb2(); // 返回是否为Oracle或DB2数据库
  }

  @SuppressWarnings("unused") // 抑制未使用警告，该方法被测试框架通过反射调用
  private boolean isOracle() { // 判断当前数据库是否为Oracle，用于条件性启用测试
    return JdbcEnv.isOracle(); // 返回是否为Oracle数据库
  }
}