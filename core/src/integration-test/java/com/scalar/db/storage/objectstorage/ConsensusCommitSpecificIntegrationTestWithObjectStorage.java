package com.scalar.db.storage.objectstorage;

import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.DataType;
import com.scalar.db.transaction.consensuscommit.ConsensusCommitSpecificIntegrationTestBase;
import com.scalar.db.transaction.consensuscommit.Isolation;
import org.junit.jupiter.api.Disabled;

import java.util.Properties;

public class ConsensusCommitSpecificIntegrationTestWithObjectStorage // 针对ObjectStorage存储实现的ConsensusCommit特定场景集成测试类，继承自基础测试类，用于验证ConsensusCommit协议在ObjectStorage环境下的特定行为和边界情况
    extends ConsensusCommitSpecificIntegrationTestBase {

  @Override // 重写父类方法，提供ObjectStorage环境的表元数据配置
  protected TableMetadata getTableMetadata() { // 获取测试用表的元数据定义，包含账户ID、账户类型、余额等字段的完整schema
    return TableMetadata.newBuilder() // 创建表元数据构建器，用于定义表的结构、数据类型和键约束
        .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列，数据类型为整型，作为主键的一部分
        .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列，数据类型为整型，作为聚簇键
        .addColumn(BALANCE, DataType.INT) // 添加余额列，数据类型为整型，用于存储账户余额信息
        .addColumn(SOME_COLUMN, DataType.TEXT) // 添加文本列，数据类型为文本，用于测试文本类型字段的操作
        .addPartitionKey(ACCOUNT_ID) // 设置账户ID为分区键，用于数据的分片和路由
        .addClusteringKey(ACCOUNT_TYPE) // 设置账户类型为聚簇键，用于分区内的数据排序和范围查询
        .build(); // 构建并返回完整的表元数据对象
  }

  @Override // 重写父类方法，提供ObjectStorage环境的配置属性
  protected Properties getProperties(String testName) { // 获取测试所需的配置属性对象，包含ObjectStorage连接参数和ConsensusCommit协议配置
    return ConsensusCommitObjectStorageEnv.getProperties(testName); // 调用ObjectStorage环境工具类获取配置，testName参数用于区分不同测试场景的配置
  }

  @Override // 重写父类方法，针对索引扫描场景的测试
  @Disabled("Object Storage does not support index-related operations") // 禁用此测试，因为ObjectStorage不支持索引相关操作
  public void // 测试方法：在使用索引扫描时，当存在重叠的索引键和非重叠的连接条件时，应该能够正确扫描
      scanWithIndex_PutWithOverlappedIndexKeyAndNonOverlappedConjunctionsGivenBefore_ShouldScan(
          Isolation isolation) {} // 方法体为空，因为ObjectStorage不支持索引操作，测试被禁用

  @Override // 重写父类方法，针对索引扫描异常场景的测试
  @Disabled("Object Storage does not support index-related operations") // 禁用此测试，因为ObjectStorage不支持索引相关操作
  public void // 测试方法：在使用索引扫描时，当存在重叠的Put操作和非索引列时，应该抛出非法参数异常
      scanWithIndex_OverlappingPutWithNonIndexedColumnGivenBefore_ShouldThrowIllegalArgumentException(
          Isolation isolation) {} // 方法体为空，因为ObjectStorage不支持索引操作，测试被禁用

  @Override // 重写父类方法，针对索引扫描异常场景的测试
  @Disabled("Object Storage does not support index-related operations") // 禁用此测试，因为ObjectStorage不支持索引相关操作
  public void // 测试方法：在使用索引扫描时，当存在非重叠的Put操作和索引列时，应该抛出非法参数异常
      scanWithIndex_NonOverlappingPutWithIndexedColumnGivenBefore_ShouldThrowIllegalArgumentException(
          Isolation isolation) {} // 方法体为空，因为ObjectStorage不支持索引操作，测试被禁用

  @Override // 重写父类方法，针对索引扫描异常场景的测试
  @Disabled("Object Storage does not support index-related operations") // 禁用此测试，因为ObjectStorage不支持索引相关操作
  public void // 测试方法：在使用索引扫描时，当存在重叠的Put操作和索引列时，应该抛出非法参数异常
      scanWithIndex_OverlappingPutWithIndexedColumnGivenBefore_ShouldThrowIllegalArgumentException(
          Isolation isolation) {} // 方法体为空，因为ObjectStorage不支持索引操作，测试被禁用

  @Override // 重写父类方法，针对索引扫描异常场景的测试
  @Disabled("Object Storage does not support index-related operations") // 禁用此测试，因为ObjectStorage不支持索引相关操作
  public void // 测试方法：在使用索引扫描时，当存在重叠的Put操作、索引列和连接条件时，应该抛出非法参数异常
      scanWithIndex_OverlappingPutWithIndexedColumnAndConjunctionsGivenBefore_ShouldThrowIllegalArgumentException(
          Isolation isolation) {} // 方法体为空，因为ObjectStorage不支持索引操作，测试被禁用

  @Override // 重写父类方法，针对序列化隔离级别下索引扫描异常场景的测试
  @Disabled("Object Storage does not support index-related operations") // 禁用此测试，因为ObjectStorage不支持索引相关操作
  public void scan_ScanWithIndexGiven_WithSerializable_ShouldThrowIllegalArgumentException() {} // 测试方法：在序列化隔离级别下使用索引扫描时，应该抛出非法参数异常，方法体为空因为测试被禁用

  @Override // 重写父类方法，针对序列化隔离级别下索引获取异常场景的测试
  @Disabled("Object Storage does not support index-related operations") // 禁用此测试，因为ObjectStorage不支持索引相关操作
  public void get_GetWithIndexGiven_WithSerializable_ShouldThrowIllegalArgumentException() {} // 测试方法：在序列化隔离级别下使用索引获取时，应该抛出非法参数异常，方法体为空因为测试被禁用

  @Override // 重写父类方法，针对索引获取并更新场景的测试
  @Disabled("Object Storage does not support index-related operations") // 禁用此测试，因为ObjectStorage不支持索引相关操作
  public void getAndUpdate_GetWithIndexGiven_ShouldUpdate(Isolation isolation) {} // 测试方法：使用索引获取并更新数据时，应该能够正确更新，isolation参数指定隔离级别，方法体为空因为测试被禁用

  @Override // 重写父类方法，针对索引扫描并更新场景的测试
  @Disabled("Object Storage does not support index-related operations") // 禁用此测试，因为ObjectStorage不支持索引相关操作
  public void scanAndUpdate_ScanWithIndexGiven_ShouldUpdate(Isolation isolation) {} // 测试方法：使用索引扫描并更新数据时，应该能够正确更新，isolation参数指定隔离级别，方法体为空因为测试被禁用
} // 类结束大括号，标记ConsensusCommitSpecificIntegrationTestWithObjectStorage类的结束
