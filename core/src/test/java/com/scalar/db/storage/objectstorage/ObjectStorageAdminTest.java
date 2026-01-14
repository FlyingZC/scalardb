package com.scalar.db.storage.objectstorage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.core.type.TypeReference;
import com.google.common.collect.ImmutableMap;
import com.scalar.db.api.Scan.Ordering.Order;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.DataType;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.assertj.core.util.Sets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class ObjectStorageAdminTest { // ObjectStorageAdmin的单元测试类，用于测试对象存储管理功能的各种操作
  private static final String METADATA_NAMESPACE = "scalardb"; // 元数据命名空间常量，用于存储ScalarDB的系统元数据

  @Mock private ObjectStorageWrapper wrapper; // Mock的对象存储包装器，用于模拟对象存储操作
  @Mock private ObjectStorageConfig config; // Mock的对象存储配置，用于模拟配置参数
  @Captor private ArgumentCaptor<String> payloadCaptor; // 参数捕获器，用于捕获方法调用时的字符串参数
  private ObjectStorageAdmin admin; // 被测试的ObjectStorageAdmin实例

  @BeforeEach
  public void setUp() throws Exception { // 每个测试方法执行前的初始化方法
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解，自动创建Mock对象

    when(config.getMetadataNamespace()).thenReturn(METADATA_NAMESPACE); // 配置Mock对象返回元数据命名空间
    admin = new ObjectStorageAdmin(wrapper, config); // 创建ObjectStorageAdmin实例，传入Mock的wrapper和config
  }

  @Test
  public void getTableMetadata_ShouldReturnCorrectTableMetadata() throws Exception { // 测试获取表元数据功能是否正确返回表元数据
    // Arrange
    String namespace = "ns"; // 测试用命名空间名称
    String table = "table"; // 测试用表名
    String tableMetadataKey = namespace + ObjectStorageUtils.CONCATENATED_KEY_DELIMITER + table; // 构建表元数据键，使用命名空间和表名拼接
    String objectKey =
        ObjectStorageUtils.getObjectKey(
            METADATA_NAMESPACE, ObjectStorageAdmin.TABLE_METADATA_TABLE); // 构建对象存储中的完整对象键，包含元数据命名空间和表元数据表名

    Map<String, String> columnsMap =
        new ImmutableMap.Builder<String, String>() // 构建列名到数据类型的映射，使用ImmutableMap保证不可变性
            .put("c1", "int") // 添加列c1，类型为int
            .put("c2", "text") // 添加列c2，类型为text
            .put("c3", "bigint") // 添加列c3，类型为bigint
            .put("c4", "boolean") // 添加列c4，类型为boolean
            .put("c5", "blob") // 添加列c5，类型为blob
            .put("c6", "float") // 添加列c6，类型为float
            .put("c7", "double") // 添加列c7，类型为double
            .put("c8", "date") // 添加列c8，类型为date
            .put("c9", "time") // 添加列c9，类型为time
            .put("c10", "timestamp") // 添加列c10，类型为timestamp
            .put("c11", "timestamptz") // 添加列c11，类型为timestamptz（带时区的时间戳）
            .build(); // 构建完成不可变映射

    LinkedHashSet<String> partitionKeyNames = Sets.newLinkedHashSet("c1"); // 创建分区键集合，使用LinkedHashSet保持插入顺序，这里只有一个分区键c1
    LinkedHashSet<String> clusteringKeyNames = Sets.newLinkedHashSet("c2", "c3"); // 创建聚类键集合，包含c2和c3两个列，顺序很重要
    Map<String, String> clusteringOrders = ImmutableMap.of("c2", "ASC", "c3", "DESC"); // 构建聚类键排序映射，c2升序，c3降序

    ObjectStorageTableMetadata objectStorageTableMetadata =
        ObjectStorageTableMetadata.newBuilder() // 使用构建器模式创建对象存储表元数据
            .partitionKeyNames(partitionKeyNames) // 设置分区键名称集合
            .clusteringKeyNames(clusteringKeyNames) // 设置聚类键名称集合
            .clusteringOrders(clusteringOrders) // 设置聚类键排序方式
            .secondaryIndexNames(Collections.emptySet()) // 设置二级索引名称集合，这里为空
            .columns(columnsMap) // 设置列名到数据类型的映射
            .build(); // 构建完成对象存储表元数据对象

    Map<String, ObjectStorageTableMetadata> metadataTable = new HashMap<>(); // 创建元数据表映射，键是表元数据键，值是表元数据对象
    metadataTable.put(tableMetadataKey, objectStorageTableMetadata); // 将表元数据放入映射中
    String serializedMetadata = Serializer.serialize(metadataTable); // 将元数据表序列化为字符串，便于存储到对象存储
    ObjectStorageWrapperResponse response =
        new ObjectStorageWrapperResponse(serializedMetadata, "version1"); // 创建对象存储包装器响应，包含序列化的元数据和版本号

    when(wrapper.get(objectKey)).thenReturn(Optional.of(response)); // Mock对象存储包装器的get方法，返回包含元数据的Optional

    // Act
    TableMetadata actual = admin.getTableMetadata(namespace, table); // 调用被测试方法，获取表元数据

    // Assert
    assertThat(actual) // 断言实际返回的表元数据
        .isEqualTo( // 等于期望的表元数据
            TableMetadata.newBuilder() // 使用构建器模式构建期望的表元数据
                .addPartitionKey("c1") // 添加分区键c1
                .addClusteringKey("c2", Order.ASC) // 添加聚类键c2，升序
                .addClusteringKey("c3", Order.DESC) // 添加聚类键c3，降序
                .addColumn("c1", DataType.INT) // 添加列c1，类型为INT
                .addColumn("c2", DataType.TEXT) // 添加列c2，类型为TEXT
                .addColumn("c3", DataType.BIGINT) // 添加列c3，类型为BIGINT
                .addColumn("c4", DataType.BOOLEAN) // 添加列c4，类型为BOOLEAN
                .addColumn("c5", DataType.BLOB) // 添加列c5，类型为BLOB
                .addColumn("c6", DataType.FLOAT) // 添加列c6，类型为FLOAT
                .addColumn("c7", DataType.DOUBLE) // 添加列c7，类型为DOUBLE
                .addColumn("c8", DataType.DATE) // 添加列c8，类型为DATE
                .addColumn("c9", DataType.TIME) // 添加列c9，类型为TIME
                .addColumn("c10", DataType.TIMESTAMP) // 添加列c10，类型为TIMESTAMP
                .addColumn("c11", DataType.TIMESTAMPTZ) // 添加列c11，类型为TIMESTAMPTZ
                .build()); // 构建完成期望的表元数据对象
  }

  @Test
  public void unsupportedOperations_ShouldThrowUnsupportedException() { // 测试不支持的操作是否抛出UnsupportedOperationException异常
    // Arrange
    String namespace = "sample_ns"; // 测试用命名空间
    String table = "tbl"; // 测试用表名
    String column = "col"; // 测试用列名

    // Act
    Throwable thrown1 =
        catchThrowable(() -> admin.createIndex(namespace, table, column, Collections.emptyMap())); // 捕获创建索引操作抛出的异常
    Throwable thrown2 = catchThrowable(() -> admin.dropIndex(namespace, table, column)); // 捕获删除索引操作抛出的异常
    Throwable thrown3 =
        catchThrowable(
            () ->
                admin.importTable(
                    namespace, table, Collections.emptyMap(), Collections.emptyMap())); // 捕获导入表操作抛出的异常
    Throwable thrown4 = catchThrowable(() -> admin.dropColumnFromTable(namespace, table, column)); // 捕获从表中删除列操作抛出的异常
    Throwable thrown5 =
        catchThrowable(() -> admin.renameColumn(namespace, table, column, "newCol")); // 捕获重命名列操作抛出的异常
    Throwable thrown6 = catchThrowable(() -> admin.renameTable(namespace, table, "newTable")); // 捕获重命名表操作抛出的异常
    Throwable thrown7 =
        catchThrowable(() -> admin.alterColumnType(namespace, table, column, DataType.INT)); // 捕获修改列类型操作抛出的异常

    // Assert
    assertThat(thrown1).isInstanceOf(UnsupportedOperationException.class); // 断言创建索引操作抛出UnsupportedOperationException
    assertThat(thrown2).isInstanceOf(UnsupportedOperationException.class); // 断言删除索引操作抛出UnsupportedOperationException
    assertThat(thrown3).isInstanceOf(UnsupportedOperationException.class); // 断言导入表操作抛出UnsupportedOperationException
    assertThat(thrown4).isInstanceOf(UnsupportedOperationException.class); // 断言删除列操作抛出UnsupportedOperationException
    assertThat(thrown5).isInstanceOf(UnsupportedOperationException.class); // 断言重命名列操作抛出UnsupportedOperationException
    assertThat(thrown6).isInstanceOf(UnsupportedOperationException.class); // 断言重命名表操作抛出UnsupportedOperationException
    assertThat(thrown7).isInstanceOf(UnsupportedOperationException.class); // 断言修改列类型操作抛出UnsupportedOperationException
  }

  @Test
  public void getNamespaceNames_ShouldWorkProperly() throws Exception { // 测试获取命名空间名称列表功能是否正常工作
    // Arrange
    Map<String, ObjectStorageNamespaceMetadata> namespaceMetadataTable = new HashMap<>(); // 创建命名空间元数据表映射
    namespaceMetadataTable.put("ns1", new ObjectStorageNamespaceMetadata("ns1")); // 添加命名空间ns1的元数据
    namespaceMetadataTable.put("ns2", new ObjectStorageNamespaceMetadata("ns2")); // 添加命名空间ns2的元数据
    String serializedMetadata = Serializer.serialize(namespaceMetadataTable); // 将命名空间元数据表序列化为字符串
    ObjectStorageWrapperResponse response =
        new ObjectStorageWrapperResponse(serializedMetadata, "version1"); // 创建对象存储包装器响应，包含序列化的元数据和版本号

    when(wrapper.get(
            ObjectStorageUtils.getObjectKey(
                METADATA_NAMESPACE, ObjectStorageAdmin.NAMESPACE_METADATA_TABLE))) // Mock对象存储包装器的get方法
        .thenReturn(Optional.of(response)); // 返回包含命名空间元数据的Optional

    // Act
    Set<String> actualNamespaces = admin.getNamespaceNames(); // 调用被测试方法，获取命名空间名称集合

    // Assert
    assertThat(actualNamespaces).containsExactlyInAnyOrder("ns1", "ns2"); // 断言返回的命名空间集合包含ns1和ns2，顺序不重要
  }

  @Test
  public void getNamespaceNames_NamespaceMetadataTableDoesNotExist_ShouldReturnEmptySet()
      throws Exception { // 测试当命名空间元数据表不存在时，是否返回空集合
    // Arrange
    when(wrapper.get(
            ObjectStorageUtils.getObjectKey(
                METADATA_NAMESPACE, ObjectStorageAdmin.NAMESPACE_METADATA_TABLE))) // Mock对象存储包装器的get方法
        .thenReturn(Optional.empty()); // 返回空的Optional，表示元数据表不存在

    // Act
    Set<String> actualNamespaces = admin.getNamespaceNames(); // 调用被测试方法，获取命名空间名称集合

    // Assert
    assertThat(actualNamespaces).isEmpty(); // 断言返回的命名空间集合为空
  }

  @Test
  public void namespaceExists_WithExistingNamespace_ShouldReturnTrue() throws Exception { // 测试检查命名空间是否存在，对于已存在的命名空间应返回true
    // Arrange
    String namespace = "ns"; // 测试用命名空间名称
    Map<String, ObjectStorageNamespaceMetadata> metadataTable = new HashMap<>(); // 创建元数据表映射
    metadataTable.put(namespace, new ObjectStorageNamespaceMetadata(namespace)); // 将命名空间元数据放入映射
    String serializedMetadata = Serializer.serialize(metadataTable); // 将元数据表序列化为字符串
    ObjectStorageWrapperResponse response =
        new ObjectStorageWrapperResponse(serializedMetadata, "version1"); // 创建对象存储包装器响应

    when(wrapper.get(
            ObjectStorageUtils.getObjectKey(
                METADATA_NAMESPACE, ObjectStorageAdmin.NAMESPACE_METADATA_TABLE))) // Mock对象存储包装器的get方法
        .thenReturn(Optional.of(response)); // 返回包含元数据的Optional

    // Act & Assert
    assertThat(admin.namespaceExists(namespace)).isTrue(); // 断言命名空间存在，返回true
  }

  @Test
  public void namespaceExists_WithNonExistingNamespace_ShouldReturnFalse() throws Exception { // 测试检查命名空间是否存在，对于不存在的命名空间应返回false
    // Arrange
    when(wrapper.get(
            ObjectStorageUtils.getObjectKey(
                METADATA_NAMESPACE, ObjectStorageAdmin.NAMESPACE_METADATA_TABLE))) // Mock对象存储包装器的get方法
        .thenReturn(Optional.empty()); // 返回空的Optional，表示元数据表不存在

    // Act & Assert
    assertThat(admin.namespaceExists("ns")).isFalse(); // 断言命名空间不存在，返回false
  }

  @Test
  public void namespaceExists_WithMetadataNamespace_ShouldReturnTrue() throws Exception { // 测试检查元数据命名空间是否存在，应始终返回true
    // Act & Assert
    assertThat(admin.namespaceExists(METADATA_NAMESPACE)).isTrue(); // 断言元数据命名空间始终存在，返回true
  }

  @Test
  public void createNamespace_ShouldInsertNamespaceMetadata() throws Exception { // 测试创建命名空间功能，应正确插入命名空间元数据
    // Arrange
    String namespace = "ns"; // 测试用命名空间名称
    String expectedObjectKey =
        ObjectStorageUtils.getObjectKey(
            METADATA_NAMESPACE, ObjectStorageAdmin.NAMESPACE_METADATA_TABLE); // 构建预期的对象键

    when(wrapper.get(expectedObjectKey)).thenReturn(Optional.empty()); // Mock对象存储包装器的get方法，返回空Optional，表示元数据表不存在

    // Act
    admin.createNamespace(namespace, Collections.emptyMap()); // 调用被测试方法，创建命名空间

    // Assert
    verify(wrapper).insert(eq(expectedObjectKey), payloadCaptor.capture()); // 验证wrapper的insert方法被调用，并捕获插入的payload

    Map<String, ObjectStorageNamespaceMetadata> insertedMetadata =
        Serializer.deserialize( // 反序列化插入的元数据
            payloadCaptor.getValue(), // 获取捕获的payload值
            new TypeReference<Map<String, ObjectStorageNamespaceMetadata>>() {}); // 使用类型引用进行反序列化
    assertThat(insertedMetadata).containsKey(namespace); // 断言插入的元数据包含指定的命名空间键
    assertThat(insertedMetadata.get(namespace).getName()).isEqualTo(namespace); // 断言命名空间元数据中的名称与指定的命名空间名称一致
  }

  @Test
  public void createTable_ShouldInsertTableMetadata() throws Exception { // 测试创建表功能，应正确插入表元数据
    // Arrange
    String namespace = "ns"; // 测试用命名空间名称
    String table = "sample_table"; // 测试用表名
    TableMetadata metadata =
        TableMetadata.newBuilder() // 构建表元数据
            .addPartitionKey("c3") // 添加分区键c3
            .addClusteringKey("c1", Order.DESC) // 添加聚类键c1，降序
            .addClusteringKey("c2", Order.ASC) // 添加聚类键c2，升序
            .addColumn("c1", DataType.TEXT) // 添加列c1，类型为TEXT
            .addColumn("c2", DataType.BIGINT) // 添加列c2，类型为BIGINT
            .addColumn("c3", DataType.BOOLEAN) // 添加列c3，类型为BOOLEAN
            .build(); // 构建完成表元数据对象
    String expectedObjectKey =
        ObjectStorageUtils.getObjectKey(
            METADATA_NAMESPACE, ObjectStorageAdmin.TABLE_METADATA_TABLE); // 构建预期的对象键

    when(wrapper.get(expectedObjectKey)).thenReturn(Optional.empty()); // Mock对象存储包装器的get方法，返回空Optional

    // Act
    admin.createTable(namespace, table, metadata, Collections.emptyMap()); // 调用被测试方法，创建表

    // Assert
    verify(wrapper).insert(eq(expectedObjectKey), payloadCaptor.capture()); // 验证wrapper的insert方法被调用，并捕获插入的payload

    Map<String, ObjectStorageTableMetadata> insertedMetadata =
        Serializer.deserialize( // 反序列化插入的元数据
            payloadCaptor.getValue(), // 获取捕获的payload值
            new TypeReference<Map<String, ObjectStorageTableMetadata>>() {}); // 使用类型引用进行反序列化
    String tableMetadataKey = namespace + ObjectStorageUtils.CONCATENATED_KEY_DELIMITER + table; // 构建表元数据键
    assertThat(insertedMetadata).containsKey(tableMetadataKey); // 断言插入的元数据包含指定的表元数据键
    ObjectStorageTableMetadata tableMetadata = insertedMetadata.get(tableMetadataKey); // 获取表元数据对象
    assertThat(tableMetadata.getPartitionKeyNames()).containsExactly("c3"); // 断言分区键名称集合包含c3
    assertThat(tableMetadata.getClusteringKeyNames()).containsExactly("c1", "c2"); // 断言聚类键名称集合包含c1和c2
    assertThat(tableMetadata.getClusteringOrders()) // 断言聚类键排序映射
        .containsEntry("c1", "DESC") // 包含c1降序
        .containsEntry("c2", "ASC"); // 包含c2升序
    assertThat(tableMetadata.getColumns()) // 断言列映射
        .containsEntry("c1", "text") // 包含c1文本类型
        .containsEntry("c2", "bigint") // 包含c2大整数类型
        .containsEntry("c3", "boolean"); // 包含c3布尔类型
  }

  @Test
  public void dropNamespace_ShouldDeleteNamespaceMetadataAndDeleteMetadataTableIfEmpty()
      throws Exception { // 测试删除命名空间功能，当元数据表为空时应删除整个元数据表
    // Arrange
    String namespace = "ns"; // 测试用命名空间名称
    Map<String, ObjectStorageNamespaceMetadata> metadataTable = new HashMap<>(); // 创建元数据表映射
    metadataTable.put(namespace, new ObjectStorageNamespaceMetadata(namespace)); // 将命名空间元数据放入映射
    String serializedMetadata = Serializer.serialize(metadataTable); // 将元数据表序列化为字符串
    ObjectStorageWrapperResponse response =
        new ObjectStorageWrapperResponse(serializedMetadata, "version1"); // 创建对象存储包装器响应
    String expectedObjectKey =
        ObjectStorageUtils.getObjectKey(
            METADATA_NAMESPACE, ObjectStorageAdmin.NAMESPACE_METADATA_TABLE); // 构建预期的对象键

    when(wrapper.get(expectedObjectKey)).thenReturn(Optional.of(response)); // Mock对象存储包装器的get方法

    // Act
    admin.dropNamespace(namespace); // 调用被测试方法，删除命名空间

    // Assert
    verify(wrapper).delete(eq(expectedObjectKey), eq("version1")); // 验证wrapper的delete方法被调用，删除元数据表
  }

  @Test
  public void dropNamespace_ShouldDeleteNamespaceMetadataAndUpdateMetadataTableIfNotEmpty()
      throws Exception { // 测试删除命名空间功能，当元数据表不为空时应更新元数据表
    // Arrange
    String namespace = "ns"; // 测试用命名空间名称
    String anotherNamespace = "other_ns"; // 另一个命名空间名称
    Map<String, ObjectStorageNamespaceMetadata> metadataTable = new HashMap<>(); // 创建元数据表映射
    metadataTable.put(namespace, new ObjectStorageNamespaceMetadata(namespace)); // 将命名空间元数据放入映射
    metadataTable.put(anotherNamespace, new ObjectStorageNamespaceMetadata(anotherNamespace)); // 将另一个命名空间元数据放入映射
    String serializedMetadata = Serializer.serialize(metadataTable); // 将元数据表序列化为字符串
    ObjectStorageWrapperResponse response =
        new ObjectStorageWrapperResponse(serializedMetadata, "version1"); // 创建对象存储包装器响应
    String expectedObjectKey =
        ObjectStorageUtils.getObjectKey(
            METADATA_NAMESPACE, ObjectStorageAdmin.NAMESPACE_METADATA_TABLE); // 构建预期的对象键

    when(wrapper.get(expectedObjectKey)).thenReturn(Optional.of(response)); // Mock对象存储包装器的get方法

    // Act
    admin.dropNamespace(namespace); // 调用被测试方法，删除命名空间

    // Assert
    verify(wrapper).update(eq(expectedObjectKey), payloadCaptor.capture(), eq("version1")); // 验证wrapper的update方法被调用，并捕获更新的payload
    Map<String, ObjectStorageNamespaceMetadata> updatedMetadata =
        Serializer.deserialize( // 反序列化更新的元数据
            payloadCaptor.getValue(), // 获取捕获的payload值
            new TypeReference<Map<String, ObjectStorageNamespaceMetadata>>() {}); // 使用类型引用进行反序列化
    assertThat(updatedMetadata).doesNotContainKey(namespace); // 断言更新的元数据不包含被删除的命名空间
    assertThat(updatedMetadata).containsKey(anotherNamespace); // 断言更新的元数据仍包含另一个命名空间
  }

  @Test
  public void dropTable_ShouldDeleteTableMetadataAndDropMetadataTableIfEmpty() throws Exception { // 测试删除表功能，当元数据表为空时应删除整个元数据表
    // Arrange
    String namespace = "ns"; // 测试用命名空间名称
    String table = "table"; // 测试用表名
    String tableMetadataKey = namespace + ObjectStorageUtils.CONCATENATED_KEY_DELIMITER + table; // 构建表元数据键

    Map<String, ObjectStorageTableMetadata> metadataTable = new HashMap<>(); // 创建元数据表映射
    metadataTable.put(tableMetadataKey, ObjectStorageTableMetadata.newBuilder().build()); // 将表元数据放入映射
    String serializedMetadata = Serializer.serialize(metadataTable); // 将元数据表序列化为字符串
    ObjectStorageWrapperResponse response =
        new ObjectStorageWrapperResponse(serializedMetadata, "version1"); // 创建对象存储包装器响应
    String expectedObjectKey =
        ObjectStorageUtils.getObjectKey(
            METADATA_NAMESPACE, ObjectStorageAdmin.TABLE_METADATA_TABLE); // 构建预期的对象键

    when(wrapper.get(expectedObjectKey)).thenReturn(Optional.of(response)); // Mock对象存储包装器的get方法

    // Act
    admin.dropTable(namespace, table); // 调用被测试方法，删除表

    // Assert
    verify(wrapper).delete(eq(expectedObjectKey), eq("version1")); // 验证wrapper的delete方法被调用，删除元数据表
  }

  @Test
  public void dropTable_ShouldDeleteTableMetadataAndUpdateMetadataTableIfNotEmpty()
      throws Exception { // 测试删除表功能，当元数据表不为空时应更新元数据表
    // Arrange
    String namespace = "ns"; // 测试用命名空间名称
    String table = "table"; // 测试用表名
    String anotherTable = "tbl2"; // 另一个表名
    String tableMetadataKey = namespace + ObjectStorageUtils.CONCATENATED_KEY_DELIMITER + table; // 构建表元数据键
    String anotherTableMetadataKey =
        namespace + ObjectStorageUtils.CONCATENATED_KEY_DELIMITER + anotherTable; // 构建另一个表元数据键

    Map<String, ObjectStorageTableMetadata> metadataTable = new HashMap<>(); // 创建元数据表映射
    metadataTable.put(tableMetadataKey, ObjectStorageTableMetadata.newBuilder().build()); // 将表元数据放入映射
    metadataTable.put(anotherTableMetadataKey, ObjectStorageTableMetadata.newBuilder().build()); // 将另一个表元数据放入映射
    String serializedMetadata = Serializer.serialize(metadataTable); // 将元数据表序列化为字符串
    ObjectStorageWrapperResponse response =
        new ObjectStorageWrapperResponse(serializedMetadata, "version1"); // 创建对象存储包装器响应
    String expectedObjectKey =
        ObjectStorageUtils.getObjectKey(
            METADATA_NAMESPACE, ObjectStorageAdmin.TABLE_METADATA_TABLE); // 构建预期的对象键

    when(wrapper.get(expectedObjectKey)).thenReturn(Optional.of(response)); // Mock对象存储包装器的get方法

    // Act
    admin.dropTable(namespace, table); // 调用被测试方法，删除表

    // Assert
    verify(wrapper).update(eq(expectedObjectKey), payloadCaptor.capture(), eq("version1")); // 验证wrapper的update方法被调用，并捕获更新的payload
    Map<String, ObjectStorageTableMetadata> updatedMetadata =
        Serializer.deserialize( // 反序列化更新的元数据
            payloadCaptor.getValue(), // 获取捕获的payload值
            new TypeReference<Map<String, ObjectStorageTableMetadata>>() {}); // 使用类型引用进行反序列化
    assertThat(updatedMetadata).doesNotContainKey(tableMetadataKey); // 断言更新的元数据不包含被删除的表元数据键
    assertThat(updatedMetadata).containsKey(anotherTableMetadataKey); // 断言更新的元数据仍包含另一个表元数据键
  }

  @Test
  public void truncateTable_ShouldDeleteTableData() throws Exception { // 测试截断表功能，应删除表数据但保留元数据
    // Arrange
    String namespace = "ns"; // 测试用命名空间名称
    String table = "table"; // 测试用表名
    String tableDataPrefix = ObjectStorageUtils.getObjectKey(namespace, table, ""); // 构建表数据前缀，用于删除所有表数据

    // Act
    admin.truncateTable(namespace, table); // 调用被测试方法，截断表

    // Assert
    verify(wrapper).deleteByPrefix(tableDataPrefix); // 验证wrapper的deleteByPrefix方法被调用，删除所有表数据
    verify(wrapper, never()) // 验证wrapper的delete方法从未被调用
        .delete(
            ObjectStorageUtils.getObjectKey(
                METADATA_NAMESPACE, ObjectStorageAdmin.TABLE_METADATA_TABLE)); // 确保不删除表元数据
  }

  @Test
  public void truncateTable_WithMetadataOnlyTable_ShouldNotThrowException() throws Exception { // 测试截断只有元数据的表功能，不应抛出异常
    // Arrange
    String namespace = "ns"; // 测试用命名空间名称
    String table = "table"; // 测试用表名
    String tableDataPrefix = ObjectStorageUtils.getObjectKey(namespace, table, ""); // 构建表数据前缀

    // Act Assert
    assertThatCode(() -> admin.truncateTable(namespace, table)).doesNotThrowAnyException(); // 断言截断表操作不抛出任何异常
    verify(wrapper).deleteByPrefix(tableDataPrefix); // 验证wrapper的deleteByPrefix方法被调用
    verify(wrapper, never()) // 验证wrapper的delete方法从未被调用
        .delete(
            ObjectStorageUtils.getObjectKey(
                METADATA_NAMESPACE, ObjectStorageAdmin.TABLE_METADATA_TABLE)); // 确保不删除表元数据
  }

  @Test
  public void getNamespaceTableNames_ShouldReturnTableNamesProperly() throws Exception { // 测试获取命名空间下的表名列表功能，应正确返回表名
    // Arrange
    String namespace = "ns"; // 测试用命名空间名称
    String tableMetadataKey1 = namespace + ObjectStorageUtils.CONCATENATED_KEY_DELIMITER + "t1"; // 构建第一个表元数据键
    String tableMetadataKey2 = namespace + ObjectStorageUtils.CONCATENATED_KEY_DELIMITER + "t2"; // 构建第二个表元数据键
    String tableMetadataKey3 = "other_ns" + ObjectStorageUtils.CONCATENATED_KEY_DELIMITER + "t3"; // 构建另一个命名空间的表元数据键

    Map<String, ObjectStorageTableMetadata> metadataTable = new HashMap<>(); // 创建元数据表映射
    metadataTable.put(tableMetadataKey1, ObjectStorageTableMetadata.newBuilder().build()); // 将第一个表元数据放入映射
    metadataTable.put(tableMetadataKey2, ObjectStorageTableMetadata.newBuilder().build()); // 将第二个表元数据放入映射
    metadataTable.put(tableMetadataKey3, ObjectStorageTableMetadata.newBuilder().build()); // 将另一个命名空间的表元数据放入映射

    String serializedTableMetadata = Serializer.serialize(metadataTable); // 将表元数据表序列化为字符串
    ObjectStorageWrapperResponse tableMetadataResponse =
        new ObjectStorageWrapperResponse(serializedTableMetadata, "version1"); // 创建表元数据响应

    Map<String, ObjectStorageNamespaceMetadata> namespaceMetadata = new HashMap<>(); // 创建命名空间元数据映射
    namespaceMetadata.put(namespace, new ObjectStorageNamespaceMetadata(namespace)); // 将命名空间元数据放入映射
    String serializedNamespaceMetadata = Serializer.serialize(namespaceMetadata); // 将命名空间元数据序列化为字符串
    ObjectStorageWrapperResponse namespaceResponse =
        new ObjectStorageWrapperResponse(serializedNamespaceMetadata, "version1"); // 创建命名空间元数据响应

    String tableMetadataObjectKey =
        ObjectStorageUtils.getObjectKey(
            METADATA_NAMESPACE, ObjectStorageAdmin.TABLE_METADATA_TABLE); // 构建表元数据对象键
    String namespaceMetadataObjectKey =
        ObjectStorageUtils.getObjectKey(
            METADATA_NAMESPACE, ObjectStorageAdmin.NAMESPACE_METADATA_TABLE); // 构建命名空间元数据对象键

    when(wrapper.get(tableMetadataObjectKey)).thenReturn(Optional.of(tableMetadataResponse)); // Mock获取表元数据
    when(wrapper.get(namespaceMetadataObjectKey)).thenReturn(Optional.of(namespaceResponse)); // Mock获取命名空间元数据

    // Act
    Set<String> actualTableNames = admin.getNamespaceTableNames(namespace); // 调用被测试方法，获取命名空间下的表名集合

    // Assert
    assertThat(actualTableNames).containsExactlyInAnyOrder("t1", "t2"); // 断言返回的表名集合包含t1和t2，不包含其他命名空间的表
  }

  @Test
  public void addNewColumnToTable_ShouldWorkProperly() throws Exception { // 测试向表添加新列功能，应正确添加新列
    // Arrange
    String namespace = "ns"; // 测试用命名空间名称
    String table = "table"; // 测试用表名
    String currentColumn = "c1"; // 现有列名
    String newColumn = "c2"; // 新列名
    String tableMetadataKey = namespace + ObjectStorageUtils.CONCATENATED_KEY_DELIMITER + table; // 构建表元数据键

    LinkedHashSet<String> partitionKeyNames = Sets.newLinkedHashSet(currentColumn); // 创建分区键集合，包含现有列
    Map<String, String> columns = ImmutableMap.of(currentColumn, "text"); // 创建列映射，包含现有列及其类型
    ObjectStorageTableMetadata existingTableMetadata =
        ObjectStorageTableMetadata.newBuilder() // 构建现有的表元数据
            .partitionKeyNames(partitionKeyNames) // 设置分区键名称集合
            .secondaryIndexNames(Collections.emptySet()) // 设置二级索引名称集合为空
            .columns(columns) // 设置列映射
            .build(); // 构建完成现有的表元数据对象

    Map<String, ObjectStorageTableMetadata> metadataTable = new HashMap<>(); // 创建元数据表映射
    metadataTable.put(tableMetadataKey, existingTableMetadata); // 将现有表元数据放入映射
    String serializedMetadata = Serializer.serialize(metadataTable); // 将元数据表序列化为字符串
    ObjectStorageWrapperResponse response =
        new ObjectStorageWrapperResponse(serializedMetadata, "version1"); // 创建对象存储包装器响应
    String expectedObjectKey =
        ObjectStorageUtils.getObjectKey(
            METADATA_NAMESPACE, ObjectStorageAdmin.TABLE_METADATA_TABLE); // 构建预期的对象键

    when(wrapper.get(expectedObjectKey)).thenReturn(Optional.of(response)); // Mock对象存储包装器的get方法

    // Act
    admin.addNewColumnToTable(namespace, table, newColumn, DataType.INT); // 调用被测试方法，向表添加新列

    // Assert
    verify(wrapper).update(eq(expectedObjectKey), payloadCaptor.capture(), eq("version1")); // 验证wrapper的update方法被调用，并捕获更新的payload

    Map<String, ObjectStorageTableMetadata> updatedMetadata =
        Serializer.deserialize( // 反序列化更新的元数据
            payloadCaptor.getValue(), // 获取捕获的payload值
            new TypeReference<Map<String, ObjectStorageTableMetadata>>() {}); // 使用类型引用进行反序列化

    ObjectStorageTableMetadata updatedTableMetadata = updatedMetadata.get(tableMetadataKey); // 获取更新后的表元数据
    assertThat(updatedTableMetadata.getPartitionKeyNames()).containsExactly(currentColumn); // 断言分区键名称集合包含现有列
    assertThat(updatedTableMetadata.getColumns()) // 断言列映射
        .containsEntry(currentColumn, "text") // 包含现有列
        .containsEntry(newColumn, "int"); // 包含新列，类型为int
  }

  @Test
  public void repairNamespace_ShouldUpsertNamespaceMetadata() throws Exception { // 测试修复命名空间功能，应正确插入或更新命名空间元数据
    // Arrange
    String namespace = "ns"; // 测试用命名空间名称
    Map<String, ObjectStorageNamespaceMetadata> metadataTable = new HashMap<>(); // 创建元数据表映射
    String serializedMetadata = Serializer.serialize(metadataTable); // 将元数据表序列化为字符串
    ObjectStorageWrapperResponse response =
        new ObjectStorageWrapperResponse(serializedMetadata, "version1"); // 创建对象存储包装器响应
    String expectedObjectKey =
        ObjectStorageUtils.getObjectKey(
            METADATA_NAMESPACE, ObjectStorageAdmin.NAMESPACE_METADATA_TABLE); // 构建预期的对象键

    when(wrapper.get(expectedObjectKey)).thenReturn(Optional.of(response)); // Mock对象存储包装器的get方法

    // Act
    admin.repairNamespace(namespace, Collections.emptyMap()); // 调用被测试方法，修复命名空间

    // Assert
    verify(wrapper).insert(eq(expectedObjectKey), payloadCaptor.capture()); // 验证wrapper的insert方法被调用，并捕获插入的payload

    Map<String, ObjectStorageNamespaceMetadata> insertedMetadata =
        Serializer.deserialize( // 反序列化插入的元数据
            payloadCaptor.getValue(), // 获取捕获的payload值
            new TypeReference<Map<String, ObjectStorageNamespaceMetadata>>() {}); // 使用类型引用进行反序列化
    assertThat(insertedMetadata).containsKey(namespace); // 断言插入的元数据包含指定的命名空间键
    assertThat(insertedMetadata.get(namespace).getName()).isEqualTo(namespace); // 断言命名空间元数据中的名称与指定的命名空间名称一致
  }

  @Test
  public void repairTable_ShouldUpsertTableMetadata() throws Exception { // 测试修复表功能，应正确插入或更新表元数据
    // Arrange
    String namespace = "ns"; // 测试用命名空间名称
    String table = "tbl"; // 测试用表名
    TableMetadata tableMetadata =
        TableMetadata.newBuilder() // 构建表元数据
            .addColumn("c1", DataType.INT) // 添加列c1，类型为INT
            .addColumn("c2", DataType.TEXT) // 添加列c2，类型为TEXT
            .addColumn("c3", DataType.BIGINT) // 添加列c3，类型为BIGINT
            .addPartitionKey("c1") // 添加分区键c1
            .build(); // 构建完成表元数据对象

    Map<String, ObjectStorageTableMetadata> metadataTable = new HashMap<>(); // 创建元数据表映射
    String serializedMetadata = Serializer.serialize(metadataTable); // 将元数据表序列化为字符串
    ObjectStorageWrapperResponse response =
        new ObjectStorageWrapperResponse(serializedMetadata, "version1"); // 创建对象存储包装器响应
    String expectedObjectKey =
        ObjectStorageUtils.getObjectKey(
            METADATA_NAMESPACE, ObjectStorageAdmin.TABLE_METADATA_TABLE); // 构建预期的对象键

    when(wrapper.get(expectedObjectKey)).thenReturn(Optional.of(response)); // Mock对象存储包装器的get方法

    // Act
    admin.repairTable(namespace, table, tableMetadata, Collections.emptyMap()); // 调用被测试方法，修复表

    // Assert
    verify(wrapper).insert(eq(expectedObjectKey), payloadCaptor.capture()); // 验证wrapper的insert方法被调用，并捕获插入的payload

    Map<String, ObjectStorageTableMetadata> insertedMetadata =
        Serializer.deserialize( // 反序列化插入的元数据
            payloadCaptor.getValue(), // 获取捕获的payload值
            new TypeReference<Map<String, ObjectStorageTableMetadata>>() {}); // 使用类型引用进行反序列化

    String tableMetadataKey = namespace + ObjectStorageUtils.CONCATENATED_KEY_DELIMITER + table; // 构建表元数据键
    assertThat(insertedMetadata).containsKey(tableMetadataKey); // 断言插入的元数据包含指定的表元数据键

    ObjectStorageTableMetadata insertedTableMetadata = insertedMetadata.get(tableMetadataKey); // 获取插入的表元数据
    assertThat(insertedTableMetadata.getPartitionKeyNames()).containsExactly("c1"); // 断言分区键名称集合包含c1
    assertThat(insertedTableMetadata.getColumns()) // 断言列映射
        .containsEntry("c1", "int") // 包含c1，类型为int
        .containsEntry("c2", "text") // 包含c2，类型为text
        .containsEntry("c3", "bigint"); // 包含c3，类型为bigint
  }

  @Test
  public void upgrade_ShouldDoNothing() { // 测试升级功能，应不做任何操作
    // Arrange

    // Act Assert
    assertThatCode(() -> admin.upgrade(Collections.emptyMap())).doesNotThrowAnyException(); // 断言升级操作不抛出任何异常
  }
}