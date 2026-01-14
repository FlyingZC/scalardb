package com.scalar.db.storage.objectstorage; // 指定该类所在的包路径，位于objectstorage存储实现模块中

import com.scalar.db.api.Scan; // 导入Scan类，用于定义扫描操作的排序和范围
import com.scalar.db.api.TableMetadata; // 导入TableMetadata类，用于定义表的元数据结构
import com.scalar.db.io.DataType; // 导入DataType枚举，用于定义列的数据类型
import com.scalar.db.transaction.consensuscommit.ConsensusCommitAdminRepairIntegrationTestBase; // 导入基类，提供共识提交管理修复功能的集成测试基础框架
import java.util.Properties; // 导入Properties类，用于存储配置属性

public class ConsensusCommitAdminRepairIntegrationTestWithObjectStorage // 测试类：针对ObjectStorage存储实现的共识提交管理修复功能的集成测试，继承自基类以复用测试逻辑
    extends ConsensusCommitAdminRepairIntegrationTestBase { // 继承共识提交管理修复集成测试基类，获得基础的测试设施和方法

  @Override // 重写父类方法，提供ObjectStorage特定的表元数据配置
  protected TableMetadata getTableMetadata() { // 获取测试表的元数据定义，包括所有列的类型和主键配置
    return TableMetadata.newBuilder() // 创建表元数据构建器，用于链式调用添加列和键配置
        .addColumn(COL_NAME1, DataType.INT) // 添加第一个列COL_NAME1，类型为整数
        .addColumn(COL_NAME2, DataType.TEXT) // 添加第二个列COL_NAME2，类型为文本
        .addColumn(COL_NAME3, DataType.TEXT) // 添加第三个列COL_NAME3，类型为文本
        .addColumn(COL_NAME4, DataType.INT) // 添加第四个列COL_NAME4，类型为整数
        .addColumn(COL_NAME5, DataType.INT) // 添加第五个列COL_NAME5，类型为整数
        .addColumn(COL_NAME6, DataType.TEXT) // 添加第六个列COL_NAME6，类型为文本
        .addColumn(COL_NAME7, DataType.BIGINT) // 添加第七个列COL_NAME7，类型为长整数
        .addColumn(COL_NAME8, DataType.FLOAT) // 添加第八个列COL_NAME8，类型为浮点数
        .addColumn(COL_NAME9, DataType.DOUBLE) // 添加第九个列COL_NAME9，类型为双精度浮点数
        .addColumn(COL_NAME10, DataType.BOOLEAN) // 添加第十个列COL_NAME10，类型为布尔值
        .addColumn(COL_NAME11, DataType.BLOB) // 添加第十一个列COL_NAME11，类型为二进制大对象
        .addColumn(COL_NAME12, DataType.DATE) // 添加第十二个列COL_NAME12，类型为日期
        .addColumn(COL_NAME13, DataType.TIME) // 添加第十三个列COL_NAME13，类型为时间
        .addColumn(COL_NAME14, DataType.TIMESTAMPTZ) // 添加第十四个列COL_NAME14，类型为带时区的时间戳
        .addColumn(COL_NAME15, DataType.TIMESTAMP) // 添加第十五个列COL_NAME15，类型为时间戳
        .addPartitionKey(COL_NAME2) // 将COL_NAME2添加为分区键，用于数据分片
        .addPartitionKey(COL_NAME1) // 将COL_NAME1添加为分区键，组合分区键用于更细粒度的分片
        .addClusteringKey(COL_NAME4, Scan.Ordering.Order.ASC) // 将COL_NAME4添加为聚类键，按升序排列
        .addClusteringKey(COL_NAME3, Scan.Ordering.Order.DESC) // 将COL_NAME3添加为聚类键，按降序排列，形成复合聚类键
        .build(); // 构建并返回完整的表元数据对象
  }

  @Override // 重写父类方法，提供ObjectStorage特定的配置属性
  protected Properties getProps(String testName) { // 获取测试所需的配置属性，testName参数用于标识不同的测试场景
    return ObjectStorageEnv.getProperties(testName); // 调用ObjectStorageEnv工具类获取ObjectStorage环境的配置属性
  }

  @Override // 重写父类方法，提供ObjectStorage特定的初始化逻辑
  protected void initialize(String testName) throws Exception { // 初始化测试环境，testName参数用于标识测试场景，可能抛出异常
    super.initialize(testName); // 调用父类初始化方法，执行基础的初始化操作
    adminTestUtils = new ObjectStorageAdminTestUtils(getProperties(testName)); // 创建ObjectStorage特定的管理测试工具实例，用于执行管理相关的测试操作
  }
}