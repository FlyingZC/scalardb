package com.scalar.db.storage.multistorage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.scalar.db.api.DistributedStorageAdmin;
import com.scalar.db.api.StorageInfo;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.api.VirtualTableInfo;
import com.scalar.db.api.VirtualTableJoinType;
import com.scalar.db.common.StorageInfoImpl;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.DataType;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class MultiStorageAdminTest { // MultiStorageAdmin的单元测试类，用于测试多存储管理器的各种管理操作行为

  protected static final String NAMESPACE1 = "test_ns1"; // 测试用的命名空间常量1
  protected static final String NAMESPACE2 = "test_ns2"; // 测试用的命名空间常量2
  protected static final String NAMESPACE3 = "test_ns3"; // 测试用的命名空间常量3
  protected static final String TABLE1 = "test_table1"; // 测试用的表名常量1
  protected static final String TABLE2 = "test_table2"; // 测试用的表名常量2
  protected static final String TABLE3 = "test_table3"; // 测试用的表名常量3

  @Mock private DistributedStorageAdmin admin1; // 模拟的第一个分布式存储管理器
  @Mock private DistributedStorageAdmin admin2; // 模拟的第二个分布式存储管理器
  @Mock private DistributedStorageAdmin admin3; // 模拟的第三个分布式存储管理器
  @Mock private TableMetadata tableMetadata; // 模拟的表元数据对象

  private MultiStorageAdmin multiStorageAdmin; // 被测试的多存储管理器实例

  @BeforeEach
  public void setUp() throws Exception { // 每个测试方法执行前的初始化设置方法
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解并自动关闭

    // Arrange
    Map<String, DistributedStorageAdmin> tableAdminMap = new HashMap<>(); // 创建表到管理器的映射关系
    tableAdminMap.put(NAMESPACE1 + "." + TABLE1, admin1); // 将NAMESPACE1.TABLE1映射到admin1
    tableAdminMap.put(NAMESPACE1 + "." + TABLE2, admin2); // 将NAMESPACE1.TABLE2映射到admin2
    MultiStorageAdmin.AdminHolder s2 = new MultiStorageAdmin.AdminHolder("s2", admin2); // 创建admin2的管理器持有者，名称为s2
    MultiStorageAdmin.AdminHolder s3 = new MultiStorageAdmin.AdminHolder("s3", admin3); // 创建admin3的管理器持有者，名称为s3
    Map<String, MultiStorageAdmin.AdminHolder> namespaceAdminMap = new HashMap<>(); // 创建命名空间到管理器持有者的映射关系
    namespaceAdminMap.put(NAMESPACE2, s2); // 将NAMESPACE2映射到s2管理器
    multiStorageAdmin = new MultiStorageAdmin(tableAdminMap, namespaceAdminMap, s3); // 创建多存储管理器实例，使用表映射、命名空间映射和默认管理器s3
  }

  @Test
  public void createNamespace_ForNamespace2_ShouldCallAdmin2() throws ExecutionException { // 测试：为NAMESPACE2创建命名空间时，应该调用admin2
    // Arrange
    String namespace = NAMESPACE2; // 设置测试用的命名空间

    // Act
    multiStorageAdmin.createNamespace(namespace); // 执行创建命名空间操作

    // Assert
    verify(admin2).createNamespace(namespace); // 验证admin2的createNamespace方法被调用了一次
  }

  @Test
  public void createNamespace_ForNamespace3_ShouldCallDefaultAdmin() throws ExecutionException { // 测试：为NAMESPACE3创建命名空间时，应该调用默认管理器admin3
    // Arrange
    String namespace = NAMESPACE3; // 设置测试用的命名空间

    // Act
    multiStorageAdmin.createNamespace(namespace); // 执行创建命名空间操作

    // Assert
    verify(admin3).createNamespace(namespace); // 验证admin3的createNamespace方法被调用了一次
  }

  @Test
  public void createTable_ForTable1InNamespace1_ShouldReturnMetadataFromAdmin1() // 测试：在NAMESPACE1中创建TABLE1时，应该调用admin1
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE1; // 设置测试用的表名

    // Act
    multiStorageAdmin.createTable(namespace, table, tableMetadata); // 执行创建表操作

    // Assert
    verify(admin1).createTable(namespace, table, tableMetadata); // 验证admin1的createTable方法被调用了一次
  }

  @Test
  public void createTable_ForTable2InNamespace1_ShouldReturnMetadataFromAdmin2() // 测试：在NAMESPACE1中创建TABLE2时，应该调用admin2
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE2; // 设置测试用的表名

    // Act
    multiStorageAdmin.createTable(namespace, table, tableMetadata); // 执行创建表操作

    // Assert
    verify(admin2).createTable(namespace, table, tableMetadata); // 验证admin2的createTable方法被调用了一次
  }

  @Test
  public void createTable_ForTable3InNamespace1_ShouldReturnMetadataFromDefaultAdmin() // 测试：在NAMESPACE1中创建TABLE3时，应该调用默认管理器admin3
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE3; // 设置测试用的表名

    // Act
    multiStorageAdmin.createTable(namespace, table, tableMetadata); // 执行创建表操作

    // Assert
    verify(admin3).createTable(namespace, table, tableMetadata); // 验证admin3的createTable方法被调用了一次
  }

  @Test
  public void createTable_ForTable1InNamespace2_ShouldReturnMetadataFromAdmin2() // 测试：在NAMESPACE2中创建TABLE1时，应该调用admin2
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE2; // 设置测试用的命名空间
    String table = TABLE1; // 设置测试用的表名

    // Act
    multiStorageAdmin.createTable(namespace, table, tableMetadata); // 执行创建表操作

    // Assert
    verify(admin2).createTable(namespace, table, tableMetadata); // 验证admin2的createTable方法被调用了一次
  }

  @Test
  public void dropTable_ForTable1InNamespace1_ShouldReturnMetadataFromAdmin1() // 测试：在NAMESPACE1中删除TABLE1时，应该调用admin1
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE1; // 设置测试用的表名

    // Act
    multiStorageAdmin.dropTable(namespace, table); // 执行删除表操作

    // Assert
    verify(admin1).dropTable(namespace, table); // 验证admin1的dropTable方法被调用了一次
  }

  @Test
  public void dropTable_ForTable2InNamespace1_ShouldReturnMetadataFromAdmin2() // 测试：在NAMESPACE1中删除TABLE2时，应该调用admin2
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE2; // 设置测试用的表名

    // Act
    multiStorageAdmin.dropTable(namespace, table); // 执行删除表操作

    // Assert
    verify(admin2).dropTable(namespace, table); // 验证admin2的dropTable方法被调用了一次
  }

  @Test
  public void dropTable_ForTable3InNamespace1_ShouldReturnMetadataFromDefaultAdmin() // 测试：在NAMESPACE1中删除TABLE3时，应该调用默认管理器admin3
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE3; // 设置测试用的表名

    // Act
    multiStorageAdmin.dropTable(namespace, table); // 执行删除表操作

    // Assert
    verify(admin3).dropTable(namespace, table); // 验证admin3的dropTable方法被调用了一次
  }

  @Test
  public void dropTable_ForTable1InNamespace2_ShouldReturnMetadataFromAdmin2() // 测试：在NAMESPACE2中删除TABLE1时，应该调用admin2
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE2; // 设置测试用的命名空间
    String table = TABLE1; // 设置测试用的表名

    // Act
    multiStorageAdmin.dropTable(namespace, table); // 执行删除表操作

    // Assert
    verify(admin2).dropTable(namespace, table); // 验证admin2的dropTable方法被调用了一次
  }

  @Test
  public void dropNamespace_ForNamespace2_ShouldCallAdmin2() throws ExecutionException { // 测试：删除NAMESPACE2时，应该调用admin2
    // Arrange
    String namespace = NAMESPACE2; // 设置测试用的命名空间

    // Act
    multiStorageAdmin.dropNamespace(namespace); // 执行删除命名空间操作

    // Assert
    verify(admin2).dropNamespace(namespace); // 验证admin2的dropNamespace方法被调用了一次
  }

  @Test
  public void dropNamespace_ForNamespace3_ShouldCallDefaultAdmin() throws ExecutionException { // 测试：删除NAMESPACE3时，应该调用默认管理器admin3
    // Arrange
    String namespace = NAMESPACE3; // 设置测试用的命名空间

    // Act
    multiStorageAdmin.dropNamespace(namespace); // 执行删除命名空间操作

    // Assert
    verify(admin3).dropNamespace(namespace); // 验证admin3的dropNamespace方法被调用了一次
  }

  @Test
  public void truncateTable_ForTable1InNamespace1_ShouldReturnMetadataFromAdmin1() // 测试：在NAMESPACE1中清空TABLE1时，应该调用admin1
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE1; // 设置测试用的表名

    // Act
    multiStorageAdmin.truncateTable(namespace, table); // 执行清空表操作

    // Assert
    verify(admin1).truncateTable(namespace, table); // 验证admin1的truncateTable方法被调用了一次
  }

  @Test
  public void truncateTable_ForTable2InNamespace1_ShouldReturnMetadataFromAdmin2() // 测试：在NAMESPACE1中清空TABLE2时，应该调用admin2
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE2; // 设置测试用的表名

    // Act
    multiStorageAdmin.truncateTable(namespace, table); // 执行清空表操作

    // Assert
    verify(admin2).truncateTable(namespace, table); // 验证admin2的truncateTable方法被调用了一次
  }

  @Test
  public void truncateTable_ForTable3InNamespace1_ShouldReturnMetadataFromDefaultAdmin() // 测试：在NAMESPACE1中清空TABLE3时，应该调用默认管理器admin3
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE3; // 设置测试用的表名

    // Act
    multiStorageAdmin.truncateTable(namespace, table); // 执行清空表操作

    // Assert
    verify(admin3).truncateTable(namespace, table); // 验证admin3的truncateTable方法被调用了一次
  }

  @Test
  public void truncateTable_ForTable1InNamespace2_ShouldReturnMetadataFromAdmin2() // 测试：在NAMESPACE2中清空TABLE1时，应该调用admin2
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE2; // 设置测试用的命名空间
    String table = TABLE1; // 设置测试用的表名

    // Act
    multiStorageAdmin.truncateTable(namespace, table); // 执行清空表操作

    // Assert
    verify(admin2).truncateTable(namespace, table); // 验证admin2的truncateTable方法被调用了一次
  }

  @Test
  public void getTableMetadata_ForTable1InNamespace1_ShouldReturnMetadataFromAdmin1() // 测试：获取NAMESPACE1中TABLE1的元数据时，应该调用admin1
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE1; // 设置测试用的表名

    // Act
    multiStorageAdmin.getTableMetadata(namespace, table); // 执行获取表元数据操作

    // Assert
    verify(admin1).getTableMetadata(namespace, table); // 验证admin1的getTableMetadata方法被调用了一次
  }

  @Test
  public void getTableMetadata_ForTable2InNamespace1_ShouldReturnMetadataFromAdmin2() // 测试：获取NAMESPACE1中TABLE2的元数据时，应该调用admin2
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE2; // 设置测试用的表名

    // Act
    multiStorageAdmin.getTableMetadata(namespace, table); // 执行获取表元数据操作

    // Assert
    verify(admin2).getTableMetadata(namespace, table); // 验证admin2的getTableMetadata方法被调用了一次
  }

  @Test
  public void getTableMetadata_ForTable3InNamespace1_ShouldReturnMetadataFromDefaultAdmin() // 测试：获取NAMESPACE1中TABLE3的元数据时，应该调用默认管理器admin3
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE3; // 设置测试用的表名

    // Act
    multiStorageAdmin.getTableMetadata(namespace, table); // 执行获取表元数据操作

    // Assert
    verify(admin3).getTableMetadata(namespace, table); // 验证admin3的getTableMetadata方法被调用了一次
  }

  @Test
  public void getTableMetadata_ForTable1InNamespace2_ShouldReturnMetadataFromAdmin2() // 测试：获取NAMESPACE2中TABLE1的元数据时，应该调用admin2
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE2; // 设置测试用的命名空间
    String table = TABLE1; // 设置测试用的表名

    // Act
    multiStorageAdmin.getTableMetadata(namespace, table); // 执行获取表元数据操作

    // Assert
    verify(admin2).getTableMetadata(namespace, table); // 验证admin2的getTableMetadata方法被调用了一次
  }

  @Test
  public void getNamespaceTableNames_ForNamespace2_ShouldCallAdmin2() throws ExecutionException { // 测试：获取NAMESPACE2中的表名列表时，应该调用admin2
    // Arrange
    String namespace = NAMESPACE2; // 设置测试用的命名空间

    // Act
    multiStorageAdmin.getNamespaceTableNames(namespace); // 执行获取命名空间表名列表操作

    // Assert
    verify(admin2).getNamespaceTableNames(namespace); // 验证admin2的getNamespaceTableNames方法被调用了一次
  }

  @Test
  public void getNamespaceTableNames_ForNamespace3_ShouldCallDefaultAdmin() // 测试：获取NAMESPACE3中的表名列表时，应该调用默认管理器admin3
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE3; // 设置测试用的命名空间

    // Act
    multiStorageAdmin.getNamespaceTableNames(namespace); // 执行获取命名空间表名列表操作

    // Assert
    verify(admin3).getNamespaceTableNames(namespace); // 验证admin3的getNamespaceTableNames方法被调用了一次
  }

  @Test
  public void namespaceExists_ForNamespace2_ShouldCallAdmin2() throws ExecutionException { // 测试：检查NAMESPACE2是否存在时，应该调用admin2
    // Arrange
    String namespace = NAMESPACE2; // 设置测试用的命名空间

    // Act
    multiStorageAdmin.namespaceExists(namespace); // 执行检查命名空间是否存在操作

    // Assert
    verify(admin2).namespaceExists(namespace); // 验证admin2的namespaceExists方法被调用了一次
  }

  @Test
  public void namespaceExists_ForNamespace3_ShouldCallDefaultAdmin() throws ExecutionException { // 测试：检查NAMESPACE3是否存在时，应该调用默认管理器admin3
    // Arrange
    String namespace = NAMESPACE3; // 设置测试用的命名空间

    // Act
    multiStorageAdmin.namespaceExists(namespace); // 执行检查命名空间是否存在操作

    // Assert
    verify(admin3).namespaceExists(namespace); // 验证admin3的namespaceExists方法被调用了一次
  }

  @Test
  public void repairTable_ForTable1InNamespace1_ShouldRepairTableInAdmin1() // 测试：修复NAMESPACE1中的TABLE1时，应该调用admin1
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE1; // 设置测试用的表名
    Map<String, String> options = ImmutableMap.of("foo", "bar"); // 设置修复选项

    // Act
    multiStorageAdmin.repairTable(namespace, table, tableMetadata, options); // 执行修复表操作

    // Assert
    verify(admin1).repairTable(namespace, table, tableMetadata, options); // 验证admin1的repairTable方法被调用了一次
  }

  @Test
  public void repairTable_ForTable2InNamespace1_ShouldRepairTableInAdmin2() // 测试：修复NAMESPACE1中的TABLE2时，应该调用admin2
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE2; // 设置测试用的表名
    Map<String, String> options = ImmutableMap.of("foo", "bar"); // 设置修复选项

    // Act
    multiStorageAdmin.repairTable(namespace, table, tableMetadata, options); // 执行修复表操作

    // Assert
    verify(admin2).repairTable(namespace, table, tableMetadata, options); // 验证admin2的repairTable方法被调用了一次
  }

  @Test
  public void repairTable_ForTable3InNamespace1_ShouldRepairTableInDefaultAdmin() // 测试：修复NAMESPACE1中的TABLE3时，应该调用默认管理器admin3
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE3; // 设置测试用的表名
    Map<String, String> options = ImmutableMap.of("foo", "bar"); // 设置修复选项

    // Act
    multiStorageAdmin.repairTable(namespace, table, tableMetadata, options); // 执行修复表操作

    // Assert
    verify(admin3).repairTable(namespace, table, tableMetadata, options); // 验证admin3的repairTable方法被调用了一次
  }

  @Test
  public void repairTable_ForTable1InNamespace2_ShouldRepairTableInAdmin2() // 测试：修复NAMESPACE2中的TABLE1时，应该调用admin2
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE2; // 设置测试用的命名空间
    String table = TABLE1; // 设置测试用的表名
    Map<String, String> options = ImmutableMap.of("foo", "bar"); // 设置修复选项

    // Act
    multiStorageAdmin.repairTable(namespace, table, tableMetadata, options); // 执行修复表操作

    // Assert
    verify(admin2).repairTable(namespace, table, tableMetadata, options); // 验证admin2的repairTable方法被调用了一次
  }

  @Test
  public void addNewColumnToTable_ForTable1InNamespace1_ShouldCallAddNewColumnOfAdmin1() // 测试：为NAMESPACE1中的TABLE1添加新列时，应该调用admin1
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE1; // 设置测试用的表名
    String column = "c1"; // 设置要添加的列名
    DataType dataType = DataType.TEXT; // 设置列的数据类型

    // Act
    multiStorageAdmin.addNewColumnToTable(namespace, table, column, dataType); // 执行添加新列操作

    // Assert
    verify(admin1).addNewColumnToTable(namespace, table, column, dataType); // 验证admin1的addNewColumnToTable方法被调用了一次
  }

  @Test
  public void addNewColumnToTable_ForTable2InNamespace1_ShouldShouldCallAddNewColumnOfAdmin2() // 测试：为NAMESPACE1中的TABLE2添加新列时，应该调用admin2
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE2; // 设置测试用的表名
    String column = "c1"; // 设置要添加的列名
    DataType dataType = DataType.TEXT; // 设置列的数据类型

    // Act
    multiStorageAdmin.addNewColumnToTable(namespace, table, column, dataType); // 执行添加新列操作

    // Assert
    verify(admin2).addNewColumnToTable(namespace, table, column, dataType); // 验证admin2的addNewColumnToTable方法被调用了一次
  }

  @Test
  public void addNewColumnToTable_ForTable3InNamespace1_ShouldCallAddNewColumnOfDefaultAdmin() // 测试：为NAMESPACE1中的TABLE3添加新列时，应该调用默认管理器admin3
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE3; // 设置测试用的表名
    String column = "c1"; // 设置要添加的列名
    DataType dataType = DataType.TEXT; // 设置列的数据类型

    // Act
    multiStorageAdmin.addNewColumnToTable(namespace, table, column, dataType); // 执行添加新列操作

    // Assert
    verify(admin3).addNewColumnToTable(namespace, table, column, dataType); // 验证admin3的addNewColumnToTable方法被调用了一次
  }

  @Test
  public void addNewColumnToTable_ForTable1InNamespace2_ShouldCallAddNewColumnOfAdmin2() // 测试：为NAMESPACE2中的TABLE1添加新列时，应该调用admin2
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE2; // 设置测试用的命名空间
    String table = TABLE1; // 设置测试用的表名
    String column = "c1"; // 设置要添加的列名
    DataType dataType = DataType.TEXT; // 设置列的数据类型

    // Act
    multiStorageAdmin.addNewColumnToTable(namespace, table, column, dataType); // 执行添加新列操作

    // Assert
    verify(admin2).addNewColumnToTable(namespace, table, column, dataType); // 验证admin2的addNewColumnToTable方法被调用了一次
  }

  @Test
  public void dropColumnFromTable_ForTable1InNamespace1_ShouldCallDropColumnFromTableOfAdmin1() // 测试：从NAMESPACE1中的TABLE1删除列时，应该调用admin1
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE1; // 设置测试用的表名
    String column = "c1"; // 设置要删除的列名

    // Act
    multiStorageAdmin.dropColumnFromTable(namespace, table, column); // 执行删除列操作

    // Assert
    verify(admin1).dropColumnFromTable(namespace, table, column); // 验证admin1的dropColumnFromTable方法被调用了一次
  }

  @Test
  public void
      dropColumnFromTable_ForTable2InNamespace1_ShouldShouldCallDropColumnFromTableOfAdmin2() // 测试：从NAMESPACE1中的TABLE2删除列时，应该调用admin2
          throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE2; // 设置测试用的表名
    String column = "c1"; // 设置要删除的列名

    // Act
    multiStorageAdmin.dropColumnFromTable(namespace, table, column); // 执行删除列操作

    // Assert
    verify(admin2).dropColumnFromTable(namespace, table, column); // 验证admin2的dropColumnFromTable方法被调用了一次
  }

  @Test
  public void
      dropColumnFromTable_ForTable3InNamespace1_ShouldCallDropColumnFromTableOfDefaultAdmin() // 测试：从NAMESPACE1中的TABLE3删除列时，应该调用默认管理器admin3
          throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE3; // 设置测试用的表名
    String column = "c1"; // 设置要删除的列名

    // Act
    multiStorageAdmin.dropColumnFromTable(namespace, table, column); // 执行删除列操作

    // Assert
    verify(admin3).dropColumnFromTable(namespace, table, column); // 验证admin3的dropColumnFromTable方法被调用了一次
  }

  @Test
  public void dropColumnFromTable_ForTable1InNamespace2_ShouldCallDropColumnFromTableOfAdmin2() // 测试：从NAMESPACE2中的TABLE1删除列时，应该调用admin2
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE2; // 设置测试用的命名空间
    String table = TABLE1; // 设置测试用的表名
    String column = "c1"; // 设置要删除的列名

    // Act
    multiStorageAdmin.dropColumnFromTable(namespace, table, column); // 执行删除列操作

    // Assert
    verify(admin2).dropColumnFromTable(namespace, table, column); // 验证admin2的dropColumnFromTable方法被调用了一次
  }

  @Test
  public void renameColumn_ForTable1InNamespace1_ShouldCallRenameColumnOfAdmin1() // 测试：重命名NAMESPACE1中TABLE1的列时，应该调用admin1
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE1; // 设置测试用的表名
    String column1 = "c1"; // 设置原列名
    String column2 = "c2"; // 设置新列名

    // Act
    multiStorageAdmin.renameColumn(namespace, table, column1, column2); // 执行重命名列操作

    // Assert
    verify(admin1).renameColumn(namespace, table, column1, column2); // 验证admin1的renameColumn方法被调用了一次
  }

  @Test
  public void renameColumn_ForTable2InNamespace1_ShouldShouldCallRenameColumnOfAdmin2() // 测试：重命名NAMESPACE1中TABLE2的列时，应该调用admin2
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE2; // 设置测试用的表名
    String column1 = "c1"; // 设置原列名
    String column2 = "c2"; // 设置新列名

    // Act
    multiStorageAdmin.renameColumn(namespace, table, column1, column2); // 执行重命名列操作

    // Assert
    verify(admin2).renameColumn(namespace, table, column1, column2); // 验证admin2的renameColumn方法被调用了一次
  }

  @Test
  public void renameColumn_ForTable3InNamespace1_ShouldCallRenameColumnOfDefaultAdmin() // 测试：重命名NAMESPACE1中TABLE3的列时，应该调用默认管理器admin3
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE3; // 设置测试用的表名
    String column1 = "c1"; // 设置原列名
    String column2 = "c2"; // 设置新列名

    // Act
    multiStorageAdmin.renameColumn(namespace, table, column1, column2); // 执行重命名列操作

    // Assert
    verify(admin3).renameColumn(namespace, table, column1, column2); // 验证admin3的renameColumn方法被调用了一次
  }

  @Test
  public void renameColumn_ForTable1InNamespace2_ShouldCallRenameColumnOfAdmin2() // 测试：重命名NAMESPACE2中TABLE1的列时，应该调用admin2
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE2; // 设置测试用的命名空间
    String table = TABLE1; // 设置测试用的表名
    String column1 = "c1"; // 设置原列名
    String column2 = "c2"; // 设置新列名

    // Act
    multiStorageAdmin.renameColumn(namespace, table, column1, column2); // 执行重命名列操作

    // Assert
    verify(admin2).renameColumn(namespace, table, column1, column2); // 验证admin2的renameColumn方法被调用了一次
  }

  @Test
  public void alterColumnType_ForTable1InNamespace1_ShouldCallAlterColumnTypeOfAdmin1() // 测试：修改NAMESPACE1中TABLE1的列类型时，应该调用admin1
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE1; // 设置测试用的表名
    String columnName = "column"; // 设置要修改类型的列名
    DataType columnType = DataType.BIGINT; // 设置新的列类型

    // Act
    multiStorageAdmin.alterColumnType(namespace, table, columnName, columnType); // 执行修改列类型操作

    // Assert
    verify(admin1).alterColumnType(namespace, table, columnName, columnType); // 验证admin1的alterColumnType方法被调用了一次
  }

  @Test
  public void alterColumnType_ForTable2InNamespace1_ShouldShouldCallAlterColumnTypeOfAdmin2() // 测试：修改NAMESPACE1中TABLE2的列类型时，应该调用admin2
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE2; // 设置测试用的表名
    String columnName = "column"; // 设置要修改类型的列名
    DataType columnType = DataType.BIGINT; // 设置新的列类型

    // Act
    multiStorageAdmin.alterColumnType(namespace, table, columnName, columnType); // 执行修改列类型操作

    // Assert
    verify(admin2).alterColumnType(namespace, table, columnName, columnType); // 验证admin2的alterColumnType方法被调用了一次
  }

  @Test
  public void alterColumnType_ForTable3InNamespace1_ShouldCallAlterColumnTypeOfDefaultAdmin() // 测试：修改NAMESPACE1中TABLE3的列类型时，应该调用默认管理器admin3
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE3; // 设置测试用的表名
    String columnName = "column"; // 设置要修改类型的列名
    DataType columnType = DataType.BIGINT; // 设置新的列类型

    // Act
    multiStorageAdmin.alterColumnType(namespace, table, columnName, columnType); // 执行修改列类型操作

    // Assert
    verify(admin3).alterColumnType(namespace, table, columnName, columnType); // 验证admin3的alterColumnType方法被调用了一次
  }

  @Test
  public void alterColumnType_ForTable1InNamespace2_ShouldCallAlterColumnTypeOfAdmin2() // 测试：修改NAMESPACE2中TABLE1的列类型时，应该调用admin2
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE2; // 设置测试用的命名空间
    String table = TABLE1; // 设置测试用的表名
    String columnName = "col"; // 设置要修改类型的列名
    DataType columnType = DataType.BIGINT; // 设置新的列类型

    // Act
    multiStorageAdmin.alterColumnType(namespace, table, columnName, columnType); // 执行修改列类型操作

    // Assert
    verify(admin2).alterColumnType(namespace, table, columnName, columnType); // 验证admin2的alterColumnType方法被调用了一次
  }

  @Test
  public void renameTable_ForTable1InNamespace1_ShouldCallRenameTableOfAdmin1() // 测试：重命名NAMESPACE1中的TABLE1时，应该调用admin1
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String oldTableName = TABLE1; // 设置原表名
    String newTableName = "new_" + TABLE1; // 设置新表名

    // Act
    multiStorageAdmin.renameTable(namespace, oldTableName, newTableName); // 执行重命名表操作

    // Assert
    verify(admin1).renameTable(namespace, oldTableName, newTableName); // 验证admin1的renameTable方法被调用了一次
  }

  @Test
  public void renameTable_ForTable2InNamespace1_ShouldShouldCallRenameTableOfAdmin2() // 测试：重命名NAMESPACE1中的TABLE2时，应该调用admin2
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String oldTableName = TABLE2; // 设置原表名
    String newTableName = "new_" + TABLE2; // 设置新表名

    // Act
    multiStorageAdmin.renameTable(namespace, oldTableName, newTableName); // 执行重命名表操作

    // Assert
    verify(admin2).renameTable(namespace, oldTableName, newTableName); // 验证admin2的renameTable方法被调用了一次
  }

  @Test
  public void renameTable_ForTable3InNamespace1_ShouldCallRenameTableOfDefaultAdmin() // 测试：重命名NAMESPACE1中的TABLE3时，应该调用默认管理器admin3
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String oldTableName = TABLE3; // 设置原表名
    String newTableName = "new_" + TABLE3; // 设置新表名

    // Act
    multiStorageAdmin.renameTable(namespace, oldTableName, newTableName); // 执行重命名表操作

    // Assert
    verify(admin3).renameTable(namespace, oldTableName, newTableName); // 验证admin3的renameTable方法被调用了一次
  }

  @Test
  public void renameTable_ForTable1InNamespace2_ShouldCallRenameTableOfAdmin2() // 测试：重命名NAMESPACE2中的TABLE1时，应该调用admin2
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE2; // 设置测试用的命名空间
    String oldTableName = TABLE1; // 设置原表名
    String newTableName = "new_" + TABLE1; // 设置新表名

    // Act
    multiStorageAdmin.renameTable(namespace, oldTableName, newTableName); // 执行重命名表操作

    // Assert
    verify(admin2).renameTable(namespace, oldTableName, newTableName); // 验证admin2的renameTable方法被调用了一次
  }

  @Test
  public void
      getNamespaceNames_WithExistingNamespacesNotInMapping_ShouldReturnExistingNamespacesInMappingAndFromDefaultAdmin() // 测试：获取命名空间列表时，应该返回映射中存在的命名空间和默认管理器中的命名空间
          throws ExecutionException {
    // Arrange
    MultiStorageAdmin.AdminHolder s1 = new MultiStorageAdmin.AdminHolder("s1", admin1); // 创建admin1的管理器持有者，名称为s1
    MultiStorageAdmin.AdminHolder s2 = new MultiStorageAdmin.AdminHolder("s2", admin2); // 创建admin2的管理器持有者，名称为s2
    MultiStorageAdmin.AdminHolder s3 = new MultiStorageAdmin.AdminHolder("s3", admin3); // 创建admin3的管理器持有者，名称为s3

    Map<String, MultiStorageAdmin.AdminHolder> namespaceAdminMap = new HashMap<>(); // 创建命名空间到管理器持有者的映射关系
    namespaceAdminMap.put("ns1", s1); // 将ns1映射到s1管理器
    namespaceAdminMap.put("ns2", s2); // 将ns2映射到s2管理器
    namespaceAdminMap.put("ns3", s2); // 将ns3映射到s2管理器
    multiStorageAdmin = new MultiStorageAdmin(Collections.emptyMap(), namespaceAdminMap, s3); // 创建多存储管理器实例，使用空的表映射、命名空间映射和默认管理器s3

    when(admin1.getNamespaceNames()).thenReturn(ImmutableSet.of("ns1", "ns2")); // 模拟admin1返回命名空间列表ns1和ns2
    when(admin2.getNamespaceNames()).thenReturn(ImmutableSet.of("ns3")); // 模拟admin2返回命名空间列表ns3
    when(admin3.getNamespaceNames()).thenReturn(ImmutableSet.of("ns4", "ns5")); // 模拟admin3返回命名空间列表ns4和ns5

    // Act
    Set<String> actualNamespaces = multiStorageAdmin.getNamespaceNames(); // 执行获取命名空间列表操作

    // Assert
    verify(admin1).getNamespaceNames(); // 验证admin1的getNamespaceNames方法被调用了一次
    verify(admin2).getNamespaceNames(); // 验证admin2的getNamespaceNames方法被调用了一次
    verify(admin3).getNamespaceNames(); // 验证admin3的getNamespaceNames方法被调用了一次
    assertThat(actualNamespaces).containsOnly("ns1", "ns3", "ns4", "ns5"); // 验证返回的命名空间列表只包含ns1、ns3、ns4和ns5
  }

  @Test
  public void getNamespaceNames_WithNamespaceInMappingButNotExisting_ShouldReturnEmptySet() // 测试：获取命名空间列表时，如果映射中的命名空间不存在，应该返回空集合
      throws ExecutionException {
    // Arrange
    MultiStorageAdmin.AdminHolder s1 = new MultiStorageAdmin.AdminHolder("s1", admin1); // 创建admin1的管理器持有者，名称为s1
    MultiStorageAdmin.AdminHolder s2 = new MultiStorageAdmin.AdminHolder("s2", admin2); // 创建admin2的管理器持有者，名称为s2
    MultiStorageAdmin.AdminHolder s3 = new MultiStorageAdmin.AdminHolder("s3", admin3); // 创建admin3的管理器持有者，名称为s3

    Map<String, MultiStorageAdmin.AdminHolder> namespaceAdminMap = new HashMap<>(); // 创建命名空间到管理器持有者的映射关系
    namespaceAdminMap.put("ns1", s1); // 将ns1映射到s1管理器
    namespaceAdminMap.put("ns2", s2); // 将ns2映射到s2管理器
    multiStorageAdmin = new MultiStorageAdmin(Collections.emptyMap(), namespaceAdminMap, s3); // 创建多存储管理器实例，使用空的表映射、命名空间映射和默认管理器s3

    when(admin1.getNamespaceNames()).thenReturn(Collections.emptySet()); // 模拟admin1返回空集合
    when(admin2.getNamespaceNames()).thenReturn(Collections.emptySet()); // 模拟admin2返回空集合
    when(admin3.getNamespaceNames()).thenReturn(Collections.emptySet()); // 模拟admin3返回空集合

    // Act
    Set<String> actualNamespaces = multiStorageAdmin.getNamespaceNames(); // 执行获取命名空间列表操作

    // Assert
    verify(admin1).getNamespaceNames(); // 验证admin1的getNamespaceNames方法被调用了一次
    verify(admin2).getNamespaceNames(); // 验证admin2的getNamespaceNames方法被调用了一次
    verify(admin3).getNamespaceNames(); // 验证admin3的getNamespaceNames方法被调用了一次
    assertThat(actualNamespaces).isEmpty(); // 验证返回的命名空间列表为空
  }

  @Test
  public void getNamespaceNames_WithExistingNamespaceButNotInMapping_ShouldReturnEmptySet() // 测试：获取命名空间列表时，如果存在的命名空间不在映射中，应该返回空集合
      throws ExecutionException {
    // Arrange
    MultiStorageAdmin.AdminHolder s1 = new MultiStorageAdmin.AdminHolder("s1", admin1); // 创建admin1的管理器持有者，名称为s1
    MultiStorageAdmin.AdminHolder s2 = new MultiStorageAdmin.AdminHolder("s2", admin2); // 创建admin2的管理器持有者，名称为s2
    MultiStorageAdmin.AdminHolder s3 = new MultiStorageAdmin.AdminHolder("s3", admin3); // 创建admin3的管理器持有者，名称为s3

    Map<String, MultiStorageAdmin.AdminHolder> namespaceAdminMap = new HashMap<>(); // 创建命名空间到管理器持有者的映射关系
    namespaceAdminMap.put("ns1", s1); // 将ns1映射到s1管理器
    namespaceAdminMap.put("ns2", s2); // 将ns2映射到s2管理器
    multiStorageAdmin = new MultiStorageAdmin(Collections.emptyMap(), namespaceAdminMap, s3); // 创建多存储管理器实例，使用空的表映射、命名空间映射和默认管理器s3

    when(admin1.getNamespaceNames()).thenReturn(ImmutableSet.of("ns2")); // 模拟admin1返回命名空间列表ns2
    when(admin2.getNamespaceNames()).thenReturn(Collections.emptySet()); // 模拟admin2返回空集合
    when(admin3.getNamespaceNames()).thenReturn(Collections.emptySet()); // 模拟admin3返回空集合

    // Act
    Set<String> actualNamespaces = multiStorageAdmin.getNamespaceNames(); // 执行获取命名空间列表操作

    // Assert
    verify(admin1).getNamespaceNames(); // 验证admin1的getNamespaceNames方法被调用了一次
    verify(admin2).getNamespaceNames(); // 验证admin2的getNamespaceNames方法被调用了一次
    verify(admin3).getNamespaceNames(); // 验证admin3的getNamespaceNames方法被调用了一次
    assertThat(actualNamespaces).isEmpty(); // 验证返回的命名空间列表为空
  }

  @Test
  public void repairNamespace_ForNamespace2_ShouldCallAdmin2() throws ExecutionException { // 测试：修复NAMESPACE2时，应该调用admin2
    // Arrange
    String namespace = NAMESPACE2; // 设置测试用的命名空间
    @SuppressWarnings("unchecked")
    Map<String, String> options = mock(Map.class); // 模拟修复选项Map

    // Act
    multiStorageAdmin.repairNamespace(namespace, options); // 执行修复命名空间操作

    // Assert
    verify(admin2).repairNamespace(namespace, options); // 验证admin2的repairNamespace方法被调用了一次
  }

  @Test
  public void repairNamespace_ForNamespace3_ShouldCallDefaultAdmin() throws ExecutionException { // 测试：修复NAMESPACE3时，应该调用默认管理器admin3
    // Arrange
    String namespace = NAMESPACE3; // 设置测试用的命名空间
    @SuppressWarnings("unchecked")
    Map<String, String> options = mock(Map.class); // 模拟修复选项Map

    // Act
    multiStorageAdmin.repairNamespace(namespace, options); // 执行修复命名空间操作

    // Assert
    verify(admin3).repairNamespace(namespace, options); // 验证admin3的repairNamespace方法被调用了一次
  }

  @Test
  public void upgrade_ShouldCallNamespaceAndDefaultAdmins() throws ExecutionException { // 测试：升级操作应该调用所有命名空间管理器和默认管理器
    // Arrange
    Map<String, String> options = ImmutableMap.of("foo", "bar"); // 设置升级选项

    MultiStorageAdmin.AdminHolder s1 = new MultiStorageAdmin.AdminHolder("s1", admin1); // 创建admin1的管理器持有者，名称为s1
    MultiStorageAdmin.AdminHolder s2 = new MultiStorageAdmin.AdminHolder("s2", admin2); // 创建admin2的管理器持有者，名称为s2

    Map<String, MultiStorageAdmin.AdminHolder> namespaceAdminMap = new HashMap<>(); // 创建命名空间到管理器持有者的映射关系
    namespaceAdminMap.put("ns1", s1); // 将ns1映射到s1管理器
    namespaceAdminMap.put("ns2", s2); // 将ns2映射到s2管理器
    multiStorageAdmin = new MultiStorageAdmin(Collections.emptyMap(), namespaceAdminMap, s2); // 创建多存储管理器实例，使用空的表映射、命名空间映射和默认管理器s2

    // Act
    multiStorageAdmin.upgrade(options); // 执行升级操作

    // Assert
    verify(admin1).upgrade(options); // 验证admin1的upgrade方法被调用了一次
    verify(admin2).upgrade(options); // 验证admin2的upgrade方法被调用了一次
  }

  @Test
  public void importTable_ForTable1InNamespace1_ShouldCallAdmin1() throws ExecutionException { // 测试：导入表到NAMESPACE1的TABLE1时，应该调用admin1
    // Arrange
    String namespace = NAMESPACE1; // 设置测试用的命名空间
    String table = TABLE1; // 设置测试用的表名
    Map<String, String> options = ImmutableMap.of("a", "b"); // 设置导入选项
    Map<String, DataType> overrideColumnsType = ImmutableMap.of("c", DataType.TIMESTAMPTZ); // 设置列类型覆盖映射

    // Act
    multiStorageAdmin.importTable(namespace, table, options, overrideColumnsType); // 执行导入表操作

    // Assert
    verify(admin1).importTable(namespace, table, options, overrideColumnsType); // 验证admin1的importTable方法被调用了一次
  }

  @Test
  public void getStorageInfo_ShouldReturnProperStorageInfo() throws ExecutionException { // 测试：获取存储信息时，应该返回正确的存储信息
    // Arrange
    MultiStorageAdmin.AdminHolder s1 = new MultiStorageAdmin.AdminHolder("s1", admin1); // 创建admin1的管理器持有者，名称为s1
    MultiStorageAdmin.AdminHolder s2 = new MultiStorageAdmin.AdminHolder("s2", admin2); // 创建admin2的管理器持有者，名称为s2
    MultiStorageAdmin.AdminHolder s3 = new MultiStorageAdmin.AdminHolder("s3", admin3); // 创建admin3的管理器持有者，名称为s3

    Map<String, MultiStorageAdmin.AdminHolder> namespaceAdminMap = new HashMap<>(); // 创建命名空间到管理器持有者的映射关系
    namespaceAdminMap.put("ns1", s1); // 将ns1映射到s1管理器
    namespaceAdminMap.put("ns2", s2); // 将ns2映射到s2管理器
    multiStorageAdmin = new MultiStorageAdmin(Collections.emptyMap(), namespaceAdminMap, s3); // 创建多存储管理器实例，使用空的表映射、命名空间映射和默认管理器s3

    when(admin1.getStorageInfo(anyString())) // 模拟admin1的getStorageInfo方法
        .thenReturn(
            new StorageInfoImpl(
                "cassandra",
                StorageInfo.MutationAtomicityUnit.PARTITION,
                Integer.MAX_VALUE,
                false)); // 返回cassandra存储信息，原子性单位为PARTITION
    when(admin2.getStorageInfo(anyString())) // 模拟admin2的getStorageInfo方法
        .thenReturn(
            new StorageInfoImpl("dynamo", StorageInfo.MutationAtomicityUnit.STORAGE, 100, false)); // 返回dynamo存储信息，原子性单位为STORAGE
    when(admin3.getStorageInfo(anyString())) // 模拟admin3的getStorageInfo方法
        .thenReturn(
            new StorageInfoImpl(
                "jdbc", StorageInfo.MutationAtomicityUnit.STORAGE, Integer.MAX_VALUE, true)); // 返回jdbc存储信息，原子性单位为STORAGE

    // Act Assert
    assertThat(multiStorageAdmin.getStorageInfo("ns1")) // 验证ns1的存储信息
        .isEqualTo(
            new StorageInfoImpl(
                "s1", StorageInfo.MutationAtomicityUnit.PARTITION, Integer.MAX_VALUE, false)); // 应该等于s1的存储信息
    assertThat(multiStorageAdmin.getStorageInfo("ns2")) // 验证ns2的存储信息
        .isEqualTo(
            new StorageInfoImpl("s2", StorageInfo.MutationAtomicityUnit.STORAGE, 100, false)); // 应该等于s2的存储信息
    assertThat(multiStorageAdmin.getStorageInfo("ns3")) // 验证ns3的存储信息
        .isEqualTo(
            new StorageInfoImpl(
                "s3", StorageInfo.MutationAtomicityUnit.STORAGE, Integer.MAX_VALUE, true)); // 应该等于s3的存储信息

    verify(admin1).getStorageInfo("ns1"); // 验证admin1的getStorageInfo方法被调用了一次，参数为ns1
    verify(admin2).getStorageInfo("ns2"); // 验证admin2的getStorageInfo方法被调用了一次，参数为ns2
    verify(admin3).getStorageInfo("ns3"); // 验证admin3的getStorageInfo方法被调用了一次，参数为ns3
  }

  @Test
  public void createVirtualTable_ProperArgumentsGiven_ShouldCallAdminProperly() // 测试：创建虚拟表时，给定正确的参数，应该正确调用管理器
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE2; // 设置虚拟表所在的命名空间
    String table = "vtable"; // 设置虚拟表名
    String leftSourceNamespace = NAMESPACE2; // 设置左源表所在的命名空间
    String leftSourceTable = "left_table"; // 设置左源表名
    String rightSourceNamespace = NAMESPACE2; // 设置右源表所在的命名空间
    String rightSourceTable = "right_table"; // 设置右源表名
    VirtualTableJoinType joinType = VirtualTableJoinType.INNER; // 设置连接类型为内连接
    Map<String, String> options = Collections.emptyMap(); // 设置选项为空Map

    // Mock getStorageInfo to return the same storage for all namespaces
    StorageInfo storageInfo =
        new StorageInfoImpl(
            "s2", StorageInfo.MutationAtomicityUnit.NAMESPACE, Integer.MAX_VALUE, true); // 创建存储信息，名称为s2，原子性单位为NAMESPACE
    when(admin2.getStorageInfo(namespace)).thenReturn(storageInfo); // 模拟admin2返回namespace的存储信息
    when(admin2.getStorageInfo(leftSourceNamespace)).thenReturn(storageInfo); // 模拟admin2返回左源命名空间的存储信息
    when(admin2.getStorageInfo(rightSourceNamespace)).thenReturn(storageInfo); // 模拟admin2返回右源命名空间的存储信息

    // Act
    multiStorageAdmin.createVirtualTable( // 执行创建虚拟表操作
        namespace,
        table,
        leftSourceNamespace,
        leftSourceTable,
        rightSourceNamespace,
        rightSourceTable,
        joinType,
        options);

    // Assert
    verify(admin2)
        .createVirtualTable( // 验证admin2的createVirtualTable方法被调用了一次
            namespace,
            table,
            leftSourceNamespace,
            leftSourceTable,
            rightSourceNamespace,
            rightSourceTable,
            joinType,
            options);
  }

  @Test
  public void

      createVirtualTable_VirtualTableInDifferentStorageFromSourceTables_ShouldThrowIllegalArgumentException() // 测试：当虚拟表与源表在不同的存储中时，应该抛出IllegalArgumentException异常
          throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE3; // 设置虚拟表所在的命名空间
    String table = "vtable"; // 设置虚拟表名
    String leftSourceNamespace = NAMESPACE2; // 设置左源表所在的命名空间
    String leftSourceTable = "left_table"; // 设置左源表名
    String rightSourceNamespace = NAMESPACE2; // 设置右源表所在的命名空间
    String rightSourceTable = "right_table"; // 设置右源表名
    VirtualTableJoinType joinType = VirtualTableJoinType.INNER; // 设置连接类型为内连接
    Map<String, String> options = Collections.emptyMap(); // 设置选项为空Map

    // Mock getStorageInfo - virtual table in s3, both sources in s2
    StorageInfo storageInfoForNamespace =
        new StorageInfoImpl(
            "s3", StorageInfo.MutationAtomicityUnit.NAMESPACE, Integer.MAX_VALUE, true); // 创建虚拟表命名空间的存储信息，名称为s3
    StorageInfo storageInfoForSources =
        new StorageInfoImpl(
            "s2", StorageInfo.MutationAtomicityUnit.NAMESPACE, Integer.MAX_VALUE, true); // 创建源表命名空间的存储信息，名称为s2
    when(admin3.getStorageInfo(namespace)).thenReturn(storageInfoForNamespace); // 模拟admin3返回虚拟表命名空间的存储信息
    when(admin2.getStorageInfo(leftSourceNamespace)).thenReturn(storageInfoForSources); // 模拟admin2返回左源命名空间的存储信息
    when(admin2.getStorageInfo(rightSourceNamespace)).thenReturn(storageInfoForSources); // 模拟admin2返回右源命名空间的存储信息

    // Act Assert
    assertThatThrownBy( // 验证抛出异常
            () ->
                multiStorageAdmin.createVirtualTable( // 执行创建虚拟表操作
                    namespace,
                    table,
                    leftSourceNamespace,
                    leftSourceTable,
                    rightSourceNamespace,
                    rightSourceTable,
                    joinType,
                    options))
        .isInstanceOf(IllegalArgumentException.class) // 验证异常类型为IllegalArgumentException
        .hasMessageContaining("virtual table must be in the same storage as its source tables"); // 验证异常消息包含指定文本
  }

  @Test
  public void
      createVirtualTable_SourceTablesInDifferentStorages_ShouldThrowIllegalArgumentException() // 测试：当源表在不同的存储中时，应该抛出IllegalArgumentException异常
          throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE2; // 设置虚拟表所在的命名空间
    String table = "vtable"; // 设置虚拟表名
    String leftSourceNamespace = NAMESPACE2; // 设置左源表所在的命名空间
    String leftSourceTable = "left_table"; // 设置左源表名
    String rightSourceNamespace = NAMESPACE3; // 设置右源表所在的命名空间
    String rightSourceTable = "right_table"; // 设置右源表名
    VirtualTableJoinType joinType = VirtualTableJoinType.INNER; // 设置连接类型为内连接
    Map<String, String> options = Collections.emptyMap(); // 设置选项为空Map

    // Mock getStorageInfo to return different storages for left and right sources
    StorageInfo storageInfo1 =
        new StorageInfoImpl(
            "s2", StorageInfo.MutationAtomicityUnit.NAMESPACE, Integer.MAX_VALUE, true); // 创建第一个存储信息，名称为s2
    StorageInfo storageInfo2 =
        new StorageInfoImpl(
            "s3", StorageInfo.MutationAtomicityUnit.NAMESPACE, Integer.MAX_VALUE, true); // 创建第二个存储信息，名称为s3
    when(admin2.getStorageInfo(namespace)).thenReturn(storageInfo1); // 模拟admin2返回虚拟表命名空间的存储信息
    when(admin2.getStorageInfo(leftSourceNamespace)).thenReturn(storageInfo1); // 模拟admin2返回左源命名空间的存储信息
    when(admin3.getStorageInfo(rightSourceNamespace)).thenReturn(storageInfo2); // 模拟admin3返回右源命名空间的存储信息

    // Act Assert
    assertThatThrownBy( // 验证抛出异常
            () ->
                multiStorageAdmin.createVirtualTable( // 执行创建虚拟表操作
                    namespace,
                    table,
                    leftSourceNamespace,
                    leftSourceTable,
                    rightSourceNamespace,
                    rightSourceTable,
                    joinType,
                    options))
        .isInstanceOf(IllegalArgumentException.class) // 验证异常类型为IllegalArgumentException
        .hasMessageContaining("source tables must be in the same storage"); // 验证异常消息包含指定文本
  }

  @Test
  public void getVirtualTableInfo_ProperArgumentsGiven_ShouldCallAdminProperly() // 测试：获取虚拟表信息时，给定正确的参数，应该正确调用管理器
      throws ExecutionException {
    // Arrange
    String namespace = NAMESPACE1; // 设置虚拟表所在的命名空间
    String table = TABLE1; // 设置虚拟表名

    VirtualTableInfo virtualTableInfo = mock(VirtualTableInfo.class); // 模拟虚拟表信息对象
    when(admin1.getVirtualTableInfo(namespace, table)).thenReturn(Optional.of(virtualTableInfo)); // 模拟admin1返回虚拟表信息

    // Act
    Optional<VirtualTableInfo> result = multiStorageAdmin.getVirtualTableInfo(namespace, table); // 执行获取虚拟表信息操作

    // Assert
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(result.get()).isEqualTo(virtualTableInfo); // 验证结果等于虚拟表信息
    verify(admin1).getVirtualTableInfo(namespace, table); // 验证admin1的getVirtualTableInfo方法被调用了一次
  }
}