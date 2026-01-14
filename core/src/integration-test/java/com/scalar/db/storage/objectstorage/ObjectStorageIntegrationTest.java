package com.scalar.db.storage.objectstorage; // 对象存储集成测试包，用于测试ObjectStorage存储实现的各种功能

import com.scalar.db.api.DistributedStorageIntegrationTestBase; // 导入分布式存储集成测试基类，提供通用的测试框架和测试方法
import com.scalar.db.api.TableMetadata; // 导入表元数据类，用于定义表的结构信息
import com.scalar.db.io.DataType; // 导入数据类型枚举，定义支持的数据类型如INT、TEXT、BOOLEAN等
import java.util.Map; // 导入Map接口，用于存储键值对集合
import java.util.Properties; // 导入Properties类，用于存储配置属性
import org.junit.jupiter.api.Disabled; // 导入Disabled注解，用于标记禁用的测试方法

public class ObjectStorageIntegrationTest extends DistributedStorageIntegrationTestBase { // 对象存储集成测试类，继承自分布式存储集成测试基类，专门用于测试ObjectStorage存储实现的各种操作和功能

  @Override // 重写父类方法，提供ObjectStorage特定的表元数据配置
  protected TableMetadata getTableMetadata() { // 获取表元数据方法，定义测试使用的表结构
    return TableMetadata.newBuilder() // 开始构建表元数据，使用建造者模式
        .addColumn(getColumnName1(), DataType.INT) // 添加第一列，数据类型为INT整数
        .addColumn(getColumnName2(), DataType.TEXT) // 添加第二列，数据类型为TEXT文本
        .addColumn(getColumnName3(), DataType.INT) // 添加第三列，数据类型为INT整数
        .addColumn(getColumnName4(), DataType.INT) // 添加第四列，数据类型为INT整数
        .addColumn(getColumnName5(), DataType.BOOLEAN) // 添加第五列，数据类型为BOOLEAN布尔值
        .addColumn(getColumnName6(), DataType.BLOB) // 添加第六列，数据类型为BLOB二进制大对象
        .addPartitionKey(getColumnName1()) // 添加分区键，使用第一列作为分区键，用于数据分片
        .addClusteringKey(getColumnName4()) // 添加聚类键，使用第四列作为聚类键，用于分区内的数据排序
        .build(); // 构建并返回完整的表元数据对象
  }

  @Override // 重写父类方法，提供ObjectStorage特定的测试配置属性
  protected Properties getProperties(String testName) { // 获取测试配置属性方法，根据测试名称返回对应的配置
    return ObjectStorageEnv.getProperties(testName); // 调用ObjectStorageEnv工具类获取测试环境配置属性，包括存储连接信息等
  }

  @Override // 重写父类方法，提供ObjectStorage特定的表创建选项
  protected Map<String, String> getCreationOptions() { // 获取表创建选项方法，返回创建表时的额外配置参数
    return ObjectStorageEnv.getCreationOptions(); // 调用ObjectStorageEnv工具类获取表创建选项配置
  }

  @Override // 重写父类方法，禁用索引相关测试
  @Disabled("Object Storage does not support index-related operations") // 禁用注解，说明对象存储不支持索引相关操作
  public void get_GetGivenForIndexedColumn_ShouldGet() {} // 禁用的测试方法，测试通过索引列获取数据，因ObjectStorage不支持索引而禁用

  @Override // 重写父类方法，禁用索引相关测试
  @Disabled("Object Storage does not support index-related operations") // 禁用注解，说明对象存储不支持索引相关操作
  public void get_GetGivenForIndexedColumnWithMatchedConjunctions_ShouldGet() {} // 禁用的测试方法，测试通过索引列和匹配的联合条件获取数据，因ObjectStorage不支持索引而禁用

  @Override // 重写父类方法，禁用索引相关测试
  @Disabled("Object Storage does not support index-related operations") // 禁用注解，说明对象存储不支持索引相关操作
  public void get_GetGivenForIndexedColumnWithUnmatchedConjunctions_ShouldReturnEmpty() {} // 禁用的测试方法，测试通过索引列和不匹配的联合条件获取数据应返回空结果，因ObjectStorage不支持索引而禁用

  @Override // 重写父类方法，禁用索引相关测试
  @Disabled("Object Storage does not support index-related operations") // 禁用注解，说明对象存储不支持索引相关操作
  public void
      get_GetGivenForIndexedColumnMatchingMultipleRecords_ShouldThrowIllegalArgumentException() {} // 禁用的测试方法，测试通过索引列匹配多条记录时应抛出非法参数异常，因ObjectStorage不支持索引而禁用

  @Override // 重写父类方法，禁用索引相关测试
  @Disabled("Object Storage does not support index-related operations") // 禁用注解，说明对象存储不支持索引相关操作
  public void scan_ScanGivenForIndexedColumn_ShouldScan() {} // 禁用的测试方法，测试通过索引列进行扫描操作，因ObjectStorage不支持索引而禁用

  @Override // 重写父类方法，禁用索引相关测试
  @Disabled("Object Storage does not support index-related operations") // 禁用注解，说明对象存储不支持索引相关操作
  public void scan_ScanGivenForNonIndexedColumn_ShouldThrowIllegalArgumentException() {} // 禁用的测试方法，测试通过非索引列进行扫描应抛出非法参数异常，因ObjectStorage不支持索引而禁用
}
