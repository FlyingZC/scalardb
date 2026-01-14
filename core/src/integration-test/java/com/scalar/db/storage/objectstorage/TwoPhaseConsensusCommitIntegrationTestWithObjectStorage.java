package com.scalar.db.storage.objectstorage;

import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.DataType;
import com.scalar.db.transaction.consensuscommit.TwoPhaseConsensusCommitIntegrationTestBase;
import java.util.Properties;
import org.junit.jupiter.api.Disabled;

public class TwoPhaseConsensusCommitIntegrationTestWithObjectStorage extends TwoPhaseConsensusCommitIntegrationTestBase { // 针对ObjectStorage的两阶段提交共识提交集成测试类，继承自基础测试类，用于验证基于ObjectStorage的两阶段提交事务功能

  @Override
  protected TableMetadata getTableMetadata() { // 重写获取表元数据的方法，定义测试表的列结构、分区键和聚簇键
    return TableMetadata.newBuilder()
        .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列，数据类型为整数
        .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列，数据类型为整数
        .addColumn(BALANCE, DataType.INT) // 添加余额列，数据类型为整数
        .addColumn(SOME_COLUMN, DataType.INT) // 添加某个测试列，数据类型为整数
        .addColumn(BOOLEAN_COL, DataType.BOOLEAN) // 添加布尔类型列，用于测试布尔值存储
        .addColumn(BIGINT_COL, DataType.BIGINT) // 添加长整型列，用于测试大整数存储
        .addColumn(FLOAT_COL, DataType.FLOAT) // 添加浮点型列，用于测试单精度浮点数
        .addColumn(DOUBLE_COL, DataType.DOUBLE) // 添加双精度浮点型列，用于测试双精度浮点数
        .addColumn(TEXT_COL, DataType.TEXT) // 添加文本列，用于测试字符串存储
        .addColumn(BLOB_COL, DataType.BLOB) // 添加二进制大对象列，用于测试二进制数据存储
        .addColumn(DATE_COL, DataType.DATE) // 添加日期列，用于测试日期类型存储
        .addColumn(TIME_COL, DataType.TIME) // 添加时间列，用于测试时间类型存储
        .addColumn(TIMESTAMP_COL, DataType.TIMESTAMP) // 添加时间戳列，用于测试时间戳类型存储
        .addColumn(TIMESTAMPTZ_COL, DataType.TIMESTAMPTZ) // 添加带时区的时间戳列，用于测试带时区的时间戳存储
        .addPartitionKey(ACCOUNT_ID) // 设置账户ID为分区键，用于数据分片
        .addClusteringKey(ACCOUNT_TYPE) // 设置账户类型为聚簇键，用于分区内数据排序
        .build(); // 构建并返回表元数据对象
  }

  @Override
  protected Properties getProps1(String testName) { // 重写获取第一个配置属性的方法，根据测试名称返回ObjectStorage的连接配置
    return ConsensusCommitObjectStorageEnv.getProperties(testName); // 调用ObjectStorage环境类的静态方法获取测试属性配置
  }

  @Override
  @Disabled("Object Storage does not support index-related operations") // 禁用此测试方法，因为ObjectStorage不支持索引相关操作
  public void get_GetGivenForIndexColumn_ShouldReturnRecords() {} // 空方法实现，测试通过索引列获取记录的功能（已被禁用）

  @Override
  @Disabled("Object Storage does not support index-related operations") // 禁用此测试方法，因为ObjectStorage不支持索引相关操作
  public void scanOrGetScanner_ScanGivenForIndexColumn_ShouldReturnRecords(ScanType scanType) {} // 空方法实现，测试通过索引列扫描记录的功能（已被禁用）
}
