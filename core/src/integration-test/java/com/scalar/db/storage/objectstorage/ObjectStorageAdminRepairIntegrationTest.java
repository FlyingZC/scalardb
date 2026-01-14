package com.scalar.db.storage.objectstorage;

import com.scalar.db.api.DistributedStorageAdminRepairIntegrationTestBase;
import com.scalar.db.api.Scan;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.DataType;
import java.util.Properties;
import org.junit.jupiter.api.Disabled;

public class ObjectStorageAdminRepairIntegrationTest // ObjectStorage存储的Admin修复功能集成测试类，继承自分布式存储Admin修复集成测试基类，用于测试ObjectStorage存储的表修复功能
    extends DistributedStorageAdminRepairIntegrationTestBase {

  @Override
  protected TableMetadata getTableMetadata() { // 获取测试表的元数据定义，包含所有列定义、分区键和聚簇键配置
    return TableMetadata.newBuilder() // 创建表元数据构建器，用于构建包含完整列定义和键配置的表元数据
        .addColumn(COL_NAME1, DataType.INT) // 添加第一列，列名为COL_NAME1，数据类型为整型INT
        .addColumn(COL_NAME2, DataType.TEXT) // 添加第二列，列名为COL_NAME2，数据类型为文本TEXT
        .addColumn(COL_NAME3, DataType.TEXT) // 添加第三列，列名为COL_NAME3，数据类型为文本TEXT
        .addColumn(COL_NAME4, DataType.INT) // 添加第四列，列名为COL_NAME4，数据类型为整型INT
        .addColumn(COL_NAME5, DataType.INT) // 添加第五列，列名为COL_NAME5，数据类型为整型INT
        .addColumn(COL_NAME6, DataType.TEXT) // 添加第六列，列名为COL_NAME6，数据类型为文本TEXT
        .addColumn(COL_NAME7, DataType.BIGINT) // 添加第七列，列名为COL_NAME7，数据类型为长整型BIGINT
        .addColumn(COL_NAME8, DataType.FLOAT) // 添加第八列，列名为COL_NAME8，数据类型为浮点型FLOAT
        .addColumn(COL_NAME9, DataType.DOUBLE) // 添加第九列，列名为COL_NAME9，数据类型为双精度浮点型DOUBLE
        .addColumn(COL_NAME10, DataType.BOOLEAN) // 添加第十列，列名为COL_NAME10，数据类型为布尔型BOOLEAN
        .addColumn(COL_NAME11, DataType.BLOB) // 添加第十一列，列名为COL_NAME11，数据类型为二进制大对象BLOB
        .addColumn(COL_NAME12, DataType.DATE) // 添加第十二列，列名为COL_NAME12，数据类型为日期DATE
        .addColumn(COL_NAME13, DataType.TIME) // 添加第十三列，列名为COL_NAME13，数据类型为时间TIME
        .addColumn(COL_NAME14, DataType.TIMESTAMPTZ) // 添加第十四列，列名为COL_NAME14，数据类型为带时区时间戳TIMESTAMPTZ
        .addColumn(COL_NAME15, DataType.TIMESTAMP) // 添加第十五列，列名为COL_NAME15，数据类型为时间戳TIMESTAMP
        .addPartitionKey(COL_NAME2) // 添加第一个分区键，使用COL_NAME2列作为复合分区键的第一部分
        .addPartitionKey(COL_NAME1) // 添加第二个分区键，使用COL_NAME1列作为复合分区键的第二部分，形成复合分区键
        .addClusteringKey(COL_NAME4, Scan.Ordering.Order.ASC) // 添加第一个聚簇键，使用COL_NAME4列，排序方式为升序ASC
        .addClusteringKey(COL_NAME3, Scan.Ordering.Order.DESC) // 添加第二个聚簇键，使用COL_NAME3列，排序方式为降序DESC，形成复合聚簇键
        .build(); // 构建并返回完整的表元数据对象
  }

  @Override
  protected Properties getProperties(String testName) { // 获取ObjectStorage存储的配置属性，用于初始化存储连接和测试环境
    return ObjectStorageEnv.getProperties(testName); // 调用ObjectStorageEnv工具类获取测试环境配置属性，传入测试名称作为参数
  }

  @Override
  protected void initialize(String testName) throws Exception { // 初始化测试环境，包括调用父类初始化和设置ObjectStorage专用的测试工具
    super.initialize(testName); // 调用父类的初始化方法，执行通用的测试环境初始化逻辑
    adminTestUtils = new ObjectStorageAdminTestUtils(getProperties(testName)); // 创建ObjectStorage专用的Admin测试工具实例，传入配置属性
  }

  @Override
  @Disabled("Object Storage does not support index-related operations") // 禁用该测试方法，因为ObjectStorage不支持索引相关操作
  public void // 测试方法：当表已存在且没有索引，而元数据指定了索引时，修复表应该创建索引（已禁用）
      repairTable_WhenTableAlreadyExistsWithoutIndexAndMetadataSpecifiesIndex_ShouldCreateIndex() {} // 空实现，因为ObjectStorage不支持索引功能
}
