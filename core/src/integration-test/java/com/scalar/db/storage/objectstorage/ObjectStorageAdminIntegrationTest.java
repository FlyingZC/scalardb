package com.scalar.db.storage.objectstorage;

import com.scalar.db.api.DistributedStorageAdminIntegrationTestBase;
import com.scalar.db.api.Scan;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.DataType;
import com.scalar.db.util.AdminTestUtils;
import java.util.Properties;
import org.junit.jupiter.api.Disabled;

public class ObjectStorageAdminIntegrationTest extends DistributedStorageAdminIntegrationTestBase { // 对象存储管理接口集成测试类，继承自分布式存储管理接口集成测试基类，用于验证对象存储的表管理功能

  @Override
  protected Properties getProperties(String testName) { // 获取测试属性配置，根据测试名称从ObjectStorageEnv获取对应的属性配置对象
    return ObjectStorageEnv.getProperties(testName);
  }

  @Override
  protected TableMetadata getTableMetadata() { // 获取表元数据定义，构建包含14个列的测试表结构，包括分区键和聚类键定义
    return TableMetadata.newBuilder()
        .addColumn(getColumnName1(), DataType.INT) // 添加第一个列，类型为INT，作为分区键之一
        .addColumn(getColumnName2(), DataType.TEXT) // 添加第二个列，类型为TEXT，作为主分区键
        .addColumn(getColumnName3(), DataType.TEXT) // 添加第三个列，类型为TEXT，作为聚类键之一
        .addColumn(getColumnName4(), DataType.INT) // 添加第四个列，类型为INT，作为主聚类键
        .addColumn(getColumnName5(), DataType.INT) // 添加第五个列，类型为INT，普通数据列
        .addColumn(getColumnName6(), DataType.TEXT) // 添加第六个列，类型为TEXT，普通数据列
        .addColumn(getColumnName7(), DataType.BIGINT) // 添加第七个列，类型为BIGINT，普通数据列
        .addColumn(getColumnName8(), DataType.FLOAT) // 添加第八个列，类型为FLOAT，普通数据列
        .addColumn(getColumnName9(), DataType.DOUBLE) // 添加第九个列，类型为DOUBLE，普通数据列
        .addColumn(getColumnName10(), DataType.BOOLEAN) // 添加第十个列，类型为BOOLEAN，普通数据列
        .addColumn(getColumnName11(), DataType.BLOB) // 添加第十一个列，类型为BLOB，普通数据列
        .addColumn(getColumnName12(), DataType.DATE) // 添加第十二个列，类型为DATE，普通数据列
        .addColumn(getColumnName13(), DataType.TIME) // 添加第十三个列，类型为TIME，普通数据列
        .addColumn(getColumnName14(), DataType.TIMESTAMPTZ) // 添加第十四个列，类型为TIMESTAMPTZ，普通数据列
        .addPartitionKey(getColumnName2()) // 添加第二个列作为主分区键
        .addPartitionKey(getColumnName1()) // 添加第一个列作为复合分区键的第二部分
        .addClusteringKey(getColumnName4(), Scan.Ordering.Order.ASC) // 添加第四个列作为主聚类键，按升序排列
        .addClusteringKey(getColumnName3(), Scan.Ordering.Order.DESC) // 添加第三个列作为第二个聚类键，按降序排列
        .build(); // 构建并返回表元数据对象
  }

  @Override
  protected boolean isIndexOnBooleanColumnSupported() { // 检查是否支持在布尔类型列上创建索引，对象存储不支持该功能
    return false;
  }

  @Override
  protected AdminTestUtils getAdminTestUtils(String testName) { // 获取管理测试工具类实例，用于辅助执行管理操作相关的测试
    return new ObjectStorageAdminTestUtils(getProperties(testName));
  }

  @Override
  @Disabled("Object Storage does not have a concept of namespaces") // 禁用测试，因为对象存储没有命名空间的概念
  public void
      dropNamespace_ForNamespaceWithNonScalarDBManagedTables_ShouldThrowIllegalArgumentException() {} // 当命名空间包含非ScalarDB管理的表时，删除命名空间应抛出非法参数异常

  @Override
  @Disabled("Object Storage does not support index-related operations") // 禁用测试，因为对象存储不支持索引相关操作
  public void createIndex_ForAllDataTypesWithExistingData_ShouldCreateIndexesCorrectly() {} // 对所有数据类型创建索引，验证在有现有数据的情况下能正确创建索引

  @Override
  @Disabled("Object Storage does not support index-related operations") // 禁用测试，因为对象存储不支持索引相关操作
  public void createIndex_ForNonExistingTable_ShouldThrowIllegalArgumentException() {} // 对不存在的表创建索引应抛出非法参数异常

  @Override
  @Disabled("Object Storage does not support index-related operations") // 禁用测试，因为对象存储不支持索引相关操作
  public void createIndex_ForNonExistingColumn_ShouldThrowIllegalArgumentException() {} // 对不存在的列创建索引应抛出非法参数异常

  @Override
  @Disabled("Object Storage does not support index-related operations") // 禁用测试，因为对象存储不支持索引相关操作
  public void createIndex_ForAlreadyExistingIndex_ShouldThrowIllegalArgumentException() {} // 对已存在索引的列再次创建索引应抛出非法参数异常

  @Override
  @Disabled("Object Storage does not support index-related operations") // 禁用测试，因为对象存储不支持索引相关操作
  public void createIndex_IfNotExists_ForAlreadyExistingIndex_ShouldNotThrowAnyException() {} // 使用IF NOT EXISTS选项对已存在索引的列创建索引，不应抛出任何异常

  @Override
  @Disabled("Object Storage does not support index-related operations") // 禁用测试，因为对象存储不支持索引相关操作
  public void dropIndex_ForAllDataTypesWithExistingData_ShouldDropIndexCorrectly() {} // 删除所有数据类型的索引，验证在有现有数据的情况下能正确删除索引

  @Override
  @Disabled("Object Storage does not support index-related operations") // 禁用测试，因为对象存储不支持索引相关操作
  public void dropIndex_ForNonExistingTable_ShouldThrowIllegalArgumentException() {} // 对不存在的表删除索引应抛出非法参数异常

  @Override
  @Disabled("Object Storage does not support index-related operations") // 禁用测试，因为对象存储不支持索引相关操作
  public void dropIndex_ForNonExistingIndex_ShouldThrowIllegalArgumentException() {} // 删除不存在的索引应抛出非法参数异常

  @Override
  @Disabled("Object Storage does not support index-related operations") // 禁用测试，因为对象存储不支持索引相关操作
  public void dropIndex_IfExists_ForNonExistingIndex_ShouldNotThrowAnyException() {} // 使用IF EXISTS选项删除不存在的索引，不应抛出任何异常

  @Override
  @Disabled("Object Storage does not support dropping columns") // 禁用测试，因为对象存储不支持删除列操作
  public void dropColumnFromTable_DropColumnForEachExistingDataType_ShouldDropColumnsCorrectly() {} // 对每种现有数据类型的列执行删除操作，验证能正确删除列

  @Override
  @Disabled("Object Storage does not support dropping columns") // 禁用测试，因为对象存储不支持删除列操作
  public void dropColumnFromTable_ForNonExistingTable_ShouldThrowIllegalArgumentException() {} // 对不存在的表删除列应抛出非法参数异常

  @Override
  @Disabled("Object Storage does not support dropping columns") // 禁用测试，因为对象存储不支持删除列操作
  public void dropColumnFromTable_ForNonExistingColumn_ShouldThrowIllegalArgumentException() {} // 删除不存在的列应抛出非法参数异常

  @Override
  @Disabled("Object Storage does not support dropping columns") // 禁用测试，因为对象存储不支持删除列操作
  public void dropColumnFromTable_ForPrimaryKeyColumn_ShouldThrowIllegalArgumentException() {} // 删除主键列应抛出非法参数异常

  @Override
  @Disabled("Object Storage does not support dropping columns") // 禁用测试，因为对象存储不支持删除列操作
  public void dropColumnFromTable_ForIndexedColumn_ShouldDropColumnAndIndexCorrectly() {} // 删除索引列应正确删除列和索引

  @Override
  @Disabled("Object Storage does not support dropping columns") // 禁用测试，因为对象存储不支持删除列操作
  public void dropColumnFromTable_IfExists_ForNonExistingColumn_ShouldNotThrowAnyException() {} // 使用IF EXISTS选项删除不存在的列，不应抛出任何异常

  @Override
  @Disabled("Object Storage does not support renaming columns") // 禁用测试，因为对象存储不支持重命名列操作
  public void renameColumn_ShouldRenameColumnCorrectly() {} // 验证能正确重命名列

  @Override
  @Disabled("Object Storage does not support renaming columns") // 禁用测试，因为对象存储不支持重命名列操作
  public void renameColumn_ForNonExistingTable_ShouldThrowIllegalArgumentException() {} // 对不存在的表重命名列应抛出非法参数异常

  @Override
  @Disabled("Object Storage does not support renaming columns") // 禁用测试，因为对象存储不支持重命名列操作
  public void renameColumn_ForNonExistingColumn_ShouldThrowIllegalArgumentException() {} // 重命名不存在的列应抛出非法参数异常

  @Override
  @Disabled("Object Storage does not support renaming columns") // 禁用测试，因为对象存储不支持重命名列操作
  public void renameColumn_ForPrimaryKeyColumn_ShouldRenameColumnCorrectly() {} // 重命名主键列应能正确执行

  @Override
  @Disabled("Object Storage does not support renaming columns") // 禁用测试，因为对象存储不支持重命名列操作
  public void renameColumn_ForIndexKeyColumn_ShouldRenameColumnAndIndexCorrectly() {} // 重命名索引键列应正确重命名列和索引

  @Override
  @Disabled("Object Storage does not support altering column types") // 禁用测试，因为对象存储不支持修改列类型操作
  public void
      alterColumnType_AlterColumnTypeFromEachExistingDataTypeToText_ShouldAlterColumnTypesCorrectly() {} // 将每种现有数据类型修改为TEXT类型，验证能正确修改列类型

  @Override
  @Disabled("Object Storage does not support altering column types") // 禁用测试，因为对象存储不支持修改列类型操作
  public void alterColumnType_WideningConversion_ShouldAlterColumnTypesCorrectly() {} // 执行类型拓宽转换，验证能正确修改列类型

  @Override
  @Disabled("Object Storage does not support altering column types") // 禁用测试，因为对象存储不支持修改列类型操作
  public void alterColumnType_ForPrimaryKeyOrIndexKeyColumn_ShouldThrowIllegalArgumentException() {} // 修改主键或索引键列的类型应抛出非法参数异常

  @Override
  @Disabled("Object Storage does not support renaming tables") // 禁用测试，因为对象存储不支持重命名表操作
  public void renameTable_ForExistingTable_ShouldRenameTableCorrectly() {} // 对已存在的表重命名，验证能正确重命名

  @Override
  @Disabled("Object Storage does not support renaming tables") // 禁用测试，因为对象存储不支持重命名表操作
  public void renameTable_ForNonExistingTable_ShouldThrowIllegalArgumentException() {} // 对不存在的表重命名应抛出非法参数异常

  @Override
  @Disabled("Object Storage does not support renaming tables") // 禁用测试，因为对象存储不支持重命名表操作
  public void renameTable_IfNewTableNameAlreadyExists_ShouldThrowIllegalArgumentException() {} // 如果新表名已存在，重命名表应抛出非法参数异常

  @Override
  @Disabled("Object Storage does not support renaming tables") // 禁用测试，因为对象存储不支持重命名表操作
  public void renameTable_ForExistingTableWithIndexes_ShouldRenameTableAndIndexesCorrectly() {} // 对有索引的已存在表重命名，应正确重命名表和索引

  @Override
  @Disabled("Object Storage does not support renaming tables") // 禁用测试，因为对象存储不支持重命名表操作
  public void renameTable_IfOnlyOneTableExists_ShouldRenameTableCorrectly() {} // 如果只有一个表存在，重命名表应能正确执行

  @Override
  @Disabled("The ScalarDB environment does not need to be upgraded with Object Storage") // 禁用测试，因为对象存储不需要升级ScalarDB环境
  public void
      upgrade_WhenMetadataTableExistsButNotNamespacesTable_ShouldCreateNamespacesTableAndImportExistingNamespaces() {} // 当元数据表存在但命名空间表不存在时，升级操作应创建命名空间表并导入现有命名空间
}