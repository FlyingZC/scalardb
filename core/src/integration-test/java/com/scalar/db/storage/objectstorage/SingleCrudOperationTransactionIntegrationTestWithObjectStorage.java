package com.scalar.db.storage.objectstorage;

import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.DataType;
import com.scalar.db.transaction.singlecrudoperation.SingleCrudOperationTransactionIntegrationTestBase;
import java.util.Properties;

public class SingleCrudOperationTransactionIntegrationTestWithObjectStorage extends SingleCrudOperationTransactionIntegrationTestBase { // 单CRUD操作事务集成测试的ObjectStorage实现类，用于验证在对象存储（如Blob Storage、S3、Cloud Storage）上使用单CRUD操作事务模式的正确性，继承自基类以复用通用测试逻辑

  @Override
  protected TableMetadata getTableMetadata() { // 重写父类方法，返回测试表的元数据定义，包含所有列的类型定义和主键配置
    return TableMetadata.newBuilder() // 创建TableMetadata构建器，用于定义测试表的结构
        .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列，数据类型为整数，作为分区键
        .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列，数据类型为整数，作为聚类键
        .addColumn(BALANCE, DataType.INT) // 添加余额列，数据类型为整数，用于存储账户余额
        .addColumn(SOME_COLUMN, DataType.INT) // 添加测试用的整数列，用于测试各种数据操作
        .addColumn(BOOLEAN_COL, DataType.BOOLEAN) // 添加布尔类型列，用于测试布尔值的存储和查询
        .addColumn(BIGINT_COL, DataType.BIGINT) // 添加长整型列，用于测试大整数的存储
        .addColumn(FLOAT_COL, DataType.FLOAT) // 添加浮点数列，用于测试单精度浮点数的存储
        .addColumn(DOUBLE_COL, DataType.DOUBLE) // 添加双精度浮点数列，用于测试高精度浮点数的存储
        .addColumn(TEXT_COL, DataType.TEXT) // 添加文本列，用于测试字符串类型的存储
        .addColumn(BLOB_COL, DataType.BLOB) // 添加二进制大对象列，用于测试二进制数据的存储
        .addColumn(DATE_COL, DataType.DATE) // 添加日期列，用于测试日期类型的存储
        .addColumn(TIME_COL, DataType.TIME) // 添加时间列，用于测试时间类型的存储
        .addColumn(TIMESTAMPTZ_COL, DataType.TIMESTAMPTZ) // 添加带时区的时间戳列，用于测试带时区的时间戳存储
        .addColumn(TIMESTAMP_COL, DataType.TIMESTAMP) // 添加时间戳列，用于测试不带时区的时间戳存储
        .addPartitionKey(ACCOUNT_ID) // 设置账户ID列为分区键，用于数据分片和快速定位
        .addClusteringKey(ACCOUNT_TYPE) // 设置账户类型列为聚类键，用于在分区内排序和范围查询
        .build(); // 构建并返回TableMetadata对象
  }

  @Override
  protected Properties getProps(String testName) { // 重写父类方法，根据测试名称获取对象存储的配置属性，包括连接端点、认证信息和性能参数
    return ObjectStorageEnv.getProperties(testName); // 调用ObjectStorageEnv工具类获取配置，传入测试名称以生成唯一的命名空间后缀，避免测试间数据冲突
  }
}
