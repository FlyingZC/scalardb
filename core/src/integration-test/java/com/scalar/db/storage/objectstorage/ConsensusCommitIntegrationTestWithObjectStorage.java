package com.scalar.db.storage.objectstorage;

import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.DataType;
import com.scalar.db.transaction.consensuscommit.ConsensusCommitIntegrationTestBase;
import java.util.Properties;
import org.junit.jupiter.api.Disabled;

public class ConsensusCommitIntegrationTestWithObjectStorage // 针对对象存储的共识提交集成测试类，继承自基础测试类，用于验证在对象存储上使用共识提交协议的事务功能
    extends ConsensusCommitIntegrationTestBase {

  @Override
  protected TableMetadata getTableMetadata() { // 重写方法，返回测试表的元数据定义，包含所有列和键结构
    return TableMetadata.newBuilder() // 创建表元数据构建器
        .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列，数据类型为INT
        .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列，数据类型为INT
        .addColumn(BALANCE, DataType.INT) // 添加余额列，数据类型为INT
        .addColumn(SOME_COLUMN, DataType.INT) // 添加某个测试列，数据类型为INT
        .addColumn(BOOLEAN_COL, DataType.BOOLEAN) // 添加布尔列，数据类型为BOOLEAN
        .addColumn(BIGINT_COL, DataType.BIGINT) // 添加长整型列，数据类型为BIGINT
        .addColumn(FLOAT_COL, DataType.FLOAT) // 添加浮点列，数据类型为FLOAT
        .addColumn(DOUBLE_COL, DataType.DOUBLE) // 添加双精度列，数据类型为DOUBLE
        .addColumn(TEXT_COL, DataType.TEXT) // 添加文本列，数据类型为TEXT
        .addColumn(BLOB_COL, DataType.BLOB) // 添加二进制大对象列，数据类型为BLOB
        .addColumn(DATE_COL, DataType.DATE) // 添加日期列，数据类型为DATE
        .addColumn(TIME_COL, DataType.TIME) // 添加时间列，数据类型为TIME
        .addColumn(TIMESTAMPTZ_COL, DataType.TIMESTAMPTZ) // 添加带时区的时间戳列，数据类型为TIMESTAMPTZ
        .addColumn(TIMESTAMP_COL, DataType.TIMESTAMP) // 添加时间戳列，数据类型为TIMESTAMP
        .addPartitionKey(ACCOUNT_ID) // 设置ACCOUNT_ID为分区键，用于数据分区
        .addClusteringKey(ACCOUNT_TYPE) // 设置ACCOUNT_TYPE为聚类键，用于分区内数据排序
        .build(); // 构建并返回表元数据对象
  }

  @Override
  protected Properties getProps(String testName) { // 重写方法，根据测试名称获取对象存储的配置属性
    return ConsensusCommitObjectStorageEnv.getProperties(testName); // 调用环境工具类获取测试配置属性
  }

  @Override
  @Disabled("Object Storage does not support index-related operations") // 禁用该测试，因为对象存储不支持索引相关操作
  public void get_GetGivenForIndexColumn_ShouldReturnRecords() {} // 空实现，测试在索引列上获取记录的功能

  @Override
  @Disabled("Object Storage does not support index-related operations") // 禁用该测试，因为对象存储不支持索引相关操作
  public void scanOrGetScanner_ScanGivenForIndexColumn_ShouldReturnRecords(ScanType scanType) {} // 空实现，测试在索引列上扫描记录的功能

  @Override
  @Disabled("Object Storage does not support index-related operations") // 禁用该测试，因为对象存储不支持索引相关操作
  public void scanOrGetScanner_ScanGivenForIndexColumnWithConjunctions_ShouldReturnRecords( // 空实现，测试在索引列上使用联合条件扫描记录的功能
      ScanType scanType) {} // 扫描类型参数，用于指定扫描的具体方式
}
