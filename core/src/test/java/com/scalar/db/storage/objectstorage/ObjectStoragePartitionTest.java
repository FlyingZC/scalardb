package com.scalar.db.storage.objectstorage; // 声明测试类所在的包路径，属于ObjectStorage存储实现的测试包

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于编写流畅的断言语句
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ的异常断言方法，用于验证是否抛出特定异常
import static org.mockito.ArgumentMatchers.anyString; // 导入Mockito的参数匹配器，用于匹配任意字符串参数
import static org.mockito.Mockito.when; // 导入Mockito的when方法，用于配置mock对象的行为

import com.scalar.db.api.ConditionBuilder; // 导入ScalarDB的条件构建器，用于构建条件表达式
import com.scalar.db.api.ConditionalExpression; // 导入ScalarDB的条件表达式接口，表示条件判断逻辑
import com.scalar.db.api.Delete; // 导入ScalarDB的Delete操作类，表示删除操作
import com.scalar.db.api.Put; // 导入ScalarDB的Put操作类，表示插入或更新操作
import com.scalar.db.api.TableMetadata; // 导入ScalarDB的表元数据接口，包含表的架构信息
import com.scalar.db.exception.storage.NoMutationException; // 导入ScalarDB的NoMutationException异常，表示没有发生变更
import com.scalar.db.io.DataType; // 导入ScalarDB的数据类型枚举，定义支持的数据类型
import com.scalar.db.io.Key; // 导入ScalarDB的Key类，表示主键或聚类键
import java.util.Collections; // 导入Java集合工具类，提供不可修改集合的创建方法
import java.util.HashMap; // 导入HashMap实现，用于存储键值对映射
import java.util.LinkedHashSet; // 导入LinkedHashSet实现，保持插入顺序的Set集合
import java.util.Map; // 导入Map接口，表示键值对映射集合
import java.util.Optional; // 导入Optional类，用于包装可能为null的值，避免空指针异常
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记在每个测试方法前执行的方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于创建mock对象
import org.mockito.MockitoAnnotations; // 导入MockitoAnnotations类，用于初始化mock注解

public class ObjectStoragePartitionTest { // 测试类，用于测试ObjectStoragePartition类的功能，验证分区记录管理、条件判断和变更操作的正确性
  private static final String NAMESPACE = "test_namespace"; // 定义测试用的命名空间常量
  private static final String TABLE = "test_table"; // 定义测试用的表名常量
  private static final String PARTITION_KEY_NAME = "pk"; // 定义分区键名称常量
  private static final String CLUSTERING_KEY_NAME = "ck"; // 定义聚类键名称常量
  private static final String COLUMN_NAME_1 = "col1"; // 定义第一个列名常量
  private static final String COLUMN_NAME_2 = "col2"; // 定义第二个列名常量
  private static final String PARTITION_KEY_VALUE = "pk1"; // 定义分区键值常量
  private static final String CLUSTERING_KEY_VALUE = "ck1"; // 定义聚类键值常量
  private static final String RECORD_ID_1 = "record1"; // 定义第一个记录ID常量
  private static final String RECORD_ID_2 = "record2"; // 定义第二个记录ID常量
  private static final int INT_VALUE_1 = 10; // 定义第一个整数值常量
  private static final int INT_VALUE_2 = 20; // 定义第二个整数值常量

  @Mock private TableMetadata metadata; // 使用Mockito创建TableMetadata的mock对象，用于模拟表元数据

  @BeforeEach // 在每个测试方法执行前运行，初始化测试环境
  public void setUp() throws Exception { // 设置方法，初始化mock对象和配置元数据行为
    MockitoAnnotations.openMocks(this).close(); // 初始化当前类中的所有Mock注解字段
    when(metadata.getPartitionKeyNames()) // 配置mock对象：当调用getPartitionKeyNames方法时
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(PARTITION_KEY_NAME))); // 返回包含分区键名称的LinkedHashSet
    when(metadata.getClusteringKeyNames()) // 配置mock对象：当调用getClusteringKeyNames方法时
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(CLUSTERING_KEY_NAME))); // 返回包含聚类键名称的LinkedHashSet
    when(metadata.getColumnDataType(anyString())).thenReturn(DataType.INT); // 配置mock对象：当调用getColumnDataType方法时，无论传入什么列名都返回INT类型
  }

  @Test // 标记为测试方法
  public void getRecord_WhenRecordExists_ShouldReturnRecord() { // 测试方法：验证当记录存在时，getRecord方法能正确返回该记录
    // Arrange // 准备阶段：设置测试数据和对象
    Map<String, ObjectStorageRecord> records = new HashMap<>(); // 创建空的记录映射
    ObjectStorageRecord record = createRecord(RECORD_ID_1, INT_VALUE_1); // 创建测试记录对象
    records.put(RECORD_ID_1, record); // 将记录放入映射中
    ObjectStoragePartition partition = createObjectStoragePartition(records); // 创建包含该记录的分区对象

    // Act // 执行阶段：调用被测试的方法
    Optional<ObjectStorageRecord> result = partition.getRecord(RECORD_ID_1); // 调用getRecord方法获取记录

    // Assert // 断言阶段：验证结果是否符合预期
    assertThat(result).isPresent(); // 验证Optional中存在值
    assertThat(result).hasValue(record); // 验证Optional中的值就是创建的记录对象
  }

  @Test // 标记为测试方法
  public void getRecord_WhenRecordDoesNotExist_ShouldReturnEmpty() { // 测试方法：验证当记录不存在时，getRecord方法返回空的Optional
    // Arrange // 准备阶段：创建空的分区对象
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建不包含任何记录的分区对象

    // Act Assert // 执行并断言阶段：调用方法并验证结果
    assertThat(partition.getRecord(RECORD_ID_1)).isEmpty(); // 验证getRecord返回的Optional为空
  }

  @Test // 标记为测试方法
  public void getRecords_WhenPartitionHasRecords_ShouldReturnAllRecords() { // 测试方法：验证当分区包含记录时，getRecords方法能返回所有记录
    // Arrange // 准备阶段：创建包含多条记录的映射
    Map<String, ObjectStorageRecord> records = new HashMap<>(); // 创建记录映射
    ObjectStorageRecord record1 = createRecord(RECORD_ID_1, INT_VALUE_1); // 创建第一条记录
    ObjectStorageRecord record2 = createRecord(RECORD_ID_2, INT_VALUE_2); // 创建第二条记录
    records.put(RECORD_ID_1, record1); // 将第一条记录放入映射
    records.put(RECORD_ID_2, record2); // 将第二条记录放入映射
    ObjectStoragePartition partition = createObjectStoragePartition(records); // 创建包含两条记录的分区对象

    // Act // 执行阶段：调用getRecords方法获取所有记录
    Map<String, ObjectStorageRecord> result = partition.getRecords(); // 获取分区中的所有记录

    // Assert // 断言阶段：验证返回的记录集合
    assertThat(result).hasSize(2); // 验证返回的记录数量为2
    assertThat(result.values()).containsExactlyInAnyOrder(record1, record2); // 验证返回的记录包含record1和record2（顺序不限）
    assertThat(result).containsKey(RECORD_ID_1); // 验证返回的映射包含RECORD_ID_1键
    assertThat(result).containsKey(RECORD_ID_2); // 验证返回的映射包含RECORD_ID_2键
  }

  @Test // 标记为测试方法
  public void isEmpty_WhenPartitionHasNoRecords_ShouldReturnTrue() { // 测试方法：验证当分区没有记录时，isEmpty方法返回true
    // Arrange // 准备阶段：创建空的分区对象
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建不包含任何记录的分区对象

    // Act & Assert // 执行并断言阶段：调用isEmpty方法并验证结果
    assertThat(partition.isEmpty()).isTrue(); // 验证isEmpty返回true
  }

  @Test // 标记为测试方法
  public void isEmpty_WhenPartitionHasRecords_ShouldReturnFalse() { // 测试方法：验证当分区有记录时，isEmpty方法返回false
    // Arrange // 准备阶段：创建包含一条记录的分区对象
    Map<String, ObjectStorageRecord> records = new HashMap<>(); // 创建记录映射
    records.put(RECORD_ID_1, createRecord(RECORD_ID_1, INT_VALUE_1)); // 添加一条记录到映射
    ObjectStoragePartition partition = createObjectStoragePartition(records); // 创建包含记录的分区对象

    // Act & Assert // 执行并断言阶段：调用isEmpty方法并验证结果
    assertThat(partition.isEmpty()).isFalse(); // 验证isEmpty返回false
  }

  @Test // 标记为测试方法
  public void applyPut_WithoutConditionAndRecordDoesNotExist_ShouldInsertRecord() throws Exception { // 测试方法：验证无条件的Put操作在记录不存在时能插入新记录
    // Arrange // 准备阶段：创建空的分区对象和Put操作
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建空的分区对象
    Put put = createPut(INT_VALUE_1); // 创建Put操作对象

    // Act // 执行阶段：调用applyPut方法应用Put操作
    partition.applyPut(put, metadata); // 将Put操作应用到分区

    // Assert // 断言阶段：验证记录是否正确插入
    Map<String, ObjectStorageRecord> records = partition.getRecords(); // 获取分区中的所有记录
    assertThat(records).hasSize(1); // 验证记录数量为1
    ObjectStorageRecord record = records.values().iterator().next(); // 获取插入的记录
    assertThat(record.getValues()).containsEntry(COLUMN_NAME_1, INT_VALUE_1); // 验证记录包含COLUMN_NAME_1列，值为INT_VALUE_1
    assertThat(record.getValues()).containsEntry(COLUMN_NAME_2, INT_VALUE_2); // 验证记录包含COLUMN_NAME_2列，值为INT_VALUE_2
  }

  @Test // 标记为测试方法
  public void applyPut_WithoutConditionAndRecordExists_ShouldUpdateRecord() throws Exception { // 测试方法：验证无条件的Put操作在记录存在时能更新记录
    // Arrange // 准备阶段：创建包含一条记录的分区对象和新的Put操作
    Map<String, ObjectStorageRecord> records = new HashMap<>(); // 创建记录映射
    String recordId = // 构建记录ID，通过连接分区键和聚类键
        PARTITION_KEY_VALUE + ObjectStorageUtils.CONCATENATED_KEY_DELIMITER + CLUSTERING_KEY_VALUE; // 使用分隔符连接分区键和聚类键值
    records.put(recordId, createRecord(recordId, INT_VALUE_1)); // 将初始记录（值为INT_VALUE_1）放入映射
    ObjectStoragePartition partition = createObjectStoragePartition(records); // 创建包含初始记录的分区对象
    Put put = createPut(INT_VALUE_2); // 创建Put操作对象（值为INT_VALUE_2）

    // Act // 执行阶段：调用applyPut方法更新记录
    partition.applyPut(put, metadata); // 将Put操作应用到分区

    // Assert // 断言阶段：验证记录是否正确更新
    Map<String, ObjectStorageRecord> resultRecords = partition.getRecords(); // 获取分区中的所有记录
    assertThat(resultRecords).hasSize(1); // 验证记录数量仍为1（没有新增）
    ObjectStorageRecord record = resultRecords.values().iterator().next(); // 获取更新后的记录
    assertThat(record.getValues()).containsEntry(COLUMN_NAME_1, INT_VALUE_2); // 验证COLUMN_NAME_1列的值已更新为INT_VALUE_2
    assertThat(record.getValues()).containsEntry(COLUMN_NAME_2, INT_VALUE_2); // 验证COLUMN_NAME_2列的值保持为INT_VALUE_2
  }

  @Test // 标记为测试方法
  public void applyPut_WithPutIfNotExistsAndRecordDoesNotExist_ShouldInsertRecord() // 测试方法：验证PutIfNotExists条件在记录不存在时能插入记录
      throws Exception { // 可能抛出异常
    // Arrange // 准备阶段：创建空的分区对象和带PutIfNotExists条件的Put操作
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建空的分区对象
    Put put = // 创建Put操作并添加PutIfNotExists条件
        Put.newBuilder(createPut(INT_VALUE_1)).condition(ConditionBuilder.putIfNotExists()).build(); // 使用构建器创建PutIfNotExists条件的Put操作

    // Act // 执行阶段：调用applyPut方法应用Put操作
    partition.applyPut(put, metadata); // 将PutIfNotExists条件的Put操作应用到分区

    // Assert // 断言阶段：验证记录是否插入
    assertThat(partition.getRecords()).hasSize(1); // 验证记录数量为1（成功插入）
  }

  @Test // 标记为测试方法
  public void applyPut_WithPutIfNotExistsAndRecordExists_ShouldThrowNoMutationException() { // 测试方法：验证PutIfNotExists条件在记录存在时抛出NoMutationException
    // Arrange // 准备阶段：创建包含一条记录的分区对象和带PutIfNotExists条件的Put操作
    Map<String, ObjectStorageRecord> records = new HashMap<>(); // 创建记录映射
    String recordId = // 构建记录ID
        PARTITION_KEY_VALUE + ObjectStorageUtils.CONCATENATED_KEY_DELIMITER + CLUSTERING_KEY_VALUE; // 使用分隔符连接分区键和聚类键值
    records.put(recordId, createRecord(recordId, INT_VALUE_1)); // 将记录放入映射
    ObjectStoragePartition partition = createObjectStoragePartition(records); // 创建包含记录的分区对象
    Put put = // 创建PutIfNotExists条件的Put操作
        Put.newBuilder(createPut(INT_VALUE_1)).condition(ConditionBuilder.putIfNotExists()).build(); // 使用构建器创建PutIfNotExists条件的Put操作

    // Act & Assert // 执行并断言阶段：验证是否抛出NoMutationException
    assertThatThrownBy(() -> partition.applyPut(put, metadata)) // 验证调用applyPut方法时抛出异常
        .isInstanceOf(NoMutationException.class); // 验证抛出的异常类型为NoMutationException
  }

  @Test // 标记为测试方法
  public void applyPut_WithPutIfExistsAndRecordExists_ShouldUpdateRecord() throws Exception { // 测试方法：验证PutIfExists条件在记录存在时能更新记录
    // Arrange // 准备阶段：创建包含一条记录的分区对象和带PutIfExists条件的Put操作
    Map<String, ObjectStorageRecord> records = new HashMap<>(); // 创建记录映射
    String recordId = // 构建记录ID
        PARTITION_KEY_VALUE + ObjectStorageUtils.CONCATENATED_KEY_DELIMITER + CLUSTERING_KEY_VALUE; // 使用分隔符连接分区键和聚类键值
    records.put(recordId, createRecord(recordId, INT_VALUE_1)); // 将记录（值为INT_VALUE_1）放入映射
    ObjectStoragePartition partition = createObjectStoragePartition(records); // 创建包含记录的分区对象
    Put put = // 创建PutIfExists条件的Put操作
        Put.newBuilder(createPut(INT_VALUE_2)).condition(ConditionBuilder.putIfExists()).build(); // 使用构建器创建PutIfExists条件的Put操作（新值为INT_VALUE_2）

    // Act // 执行阶段：调用applyPut方法更新记录
    partition.applyPut(put, metadata); // 将PutIfExists条件的Put操作应用到分区

    // Assert // 断言阶段：验证记录是否更新
    Map<String, ObjectStorageRecord> resultRecords = partition.getRecords(); // 获取分区中的所有记录
    assertThat(resultRecords).hasSize(1); // 验证记录数量仍为1
    assertThat(resultRecords.values().iterator().next().getValues()) // 获取记录的值映射
        .containsEntry(COLUMN_NAME_1, INT_VALUE_2); // 验证COLUMN_NAME_1列的值已更新为INT_VALUE_2
  }

  @Test // 标记为测试方法
  public void applyPut_WithPutIfExistsAndRecordDoesNotExist_ShouldThrowNoMutationException() { // 测试方法：验证PutIfExists条件在记录不存在时抛出NoMutationException
    // Arrange // 准备阶段：创建空的分区对象和带PutIfExists条件的Put操作
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建空的分区对象
    Put put = // 创建PutIfExists条件的Put操作
        Put.newBuilder(createPut(INT_VALUE_1)).condition(ConditionBuilder.putIfExists()).build(); // 使用构建器创建PutIfExists条件的Put操作

    // Act & Assert // 执行并断言阶段：验证是否抛出NoMutationException
    assertThatThrownBy(() -> partition.applyPut(put, metadata)) // 验证调用applyPut方法时抛出异常
        .isInstanceOf(NoMutationException.class); // 验证抛出的异常类型为NoMutationException
  }

  @Test // 标记为测试方法
  public void applyPut_WithPutIfAndConditionMatches_ShouldUpdateRecord() throws Exception { // 测试方法：验证PutIf条件在匹配时能更新记录
    // Arrange // 准备阶段：创建包含一条记录的分区对象和带PutIf条件的Put操作
    Map<String, ObjectStorageRecord> records = new HashMap<>(); // 创建记录映射
    String recordId = // 构建记录ID
        PARTITION_KEY_VALUE + ObjectStorageUtils.CONCATENATED_KEY_DELIMITER + CLUSTERING_KEY_VALUE; // 使用分隔符连接分区键和聚类键值
    records.put(recordId, createRecord(recordId, INT_VALUE_1)); // 将记录（值为INT_VALUE_1）放入映射
    ObjectStoragePartition partition = createObjectStoragePartition(records); // 创建包含记录的分区对象
    Put put = // 创建PutIf条件的Put操作，条件为COLUMN_NAME_1等于INT_VALUE_1
        Put.newBuilder(createPut(INT_VALUE_2)) // 创建基础Put操作（新值为INT_VALUE_2）
            .condition( // 添加条件
                ConditionBuilder.putIf( // 使用PutIf条件
                        ConditionBuilder.column(COLUMN_NAME_1).isEqualToInt(INT_VALUE_1)) // 条件：COLUMN_NAME_1列等于INT_VALUE_1
                    .build()) // 构建条件表达式
            .build(); // 构建Put操作

    // Act // 执行阶段：调用applyPut方法更新记录
    partition.applyPut(put, metadata); // 将PutIf条件的Put操作应用到分区

    // Assert // 断言阶段：验证记录是否更新
    Map<String, ObjectStorageRecord> resultRecords = partition.getRecords(); // 获取分区中的所有记录
    assertThat(resultRecords).hasSize(1); // 验证记录数量仍为1
    assertThat(resultRecords.values().iterator().next().getValues()) // 获取记录的值映射
        .containsEntry(COLUMN_NAME_1, INT_VALUE_2); // 验证COLUMN_NAME_1列的值已更新为INT_VALUE_2
  }

  @Test // 标记为测试方法
  public void applyPut_WithPutIfAndConditionDoesNotMatch_ShouldThrowNoMutationException() { // 测试方法：验证PutIf条件在不匹配时抛出NoMutationException
    // Arrange // 准备阶段：创建包含一条记录的分区对象和带PutIf条件的Put操作（条件不匹配）
    Map<String, ObjectStorageRecord> records = new HashMap<>(); // 创建记录映射
    String recordId = // 构建记录ID
        PARTITION_KEY_VALUE + ObjectStorageUtils.CONCATENATED_KEY_DELIMITER + CLUSTERING_KEY_VALUE; // 使用分隔符连接分区键和聚类键值
    records.put(recordId, createRecord(recordId, INT_VALUE_1)); // 将记录（值为INT_VALUE_1）放入映射
    ObjectStoragePartition partition = createObjectStoragePartition(records); // 创建包含记录的分区对象
    Put put = // 创建PutIf条件的Put操作，条件为COLUMN_NAME_1等于INT_VALUE_2（不匹配）
        Put.newBuilder(createPut(INT_VALUE_2)) // 创建基础Put操作
            .condition( // 添加条件
                ConditionBuilder.putIf( // 使用PutIf条件
                        ConditionBuilder.column(COLUMN_NAME_1).isEqualToInt(INT_VALUE_2)) // 条件：COLUMN_NAME_1列等于INT_VALUE_2（不匹配）
                    .build()) // 构建条件表达式
            .build(); // 构建Put操作

    // Act & Assert // 执行并断言阶段：验证是否抛出NoMutationException
    assertThatThrownBy(() -> partition.applyPut(put, metadata)) // 验证调用applyPut方法时抛出异常
        .isInstanceOf(NoMutationException.class); // 验证抛出的异常类型为NoMutationException
  }

  @Test // 标记为测试方法
  public void applyPut_WithPutIfAndRecordDoesNotExist_ShouldThrowNoMutationException() { // 测试方法：验证PutIf条件在记录不存在时抛出NoMutationException
    // Arrange // 准备阶段：创建空的分区对象和带PutIf条件的Put操作
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建空的分区对象
    Put put = // 创建PutIf条件的Put操作
        Put.newBuilder(createPut(INT_VALUE_1)) // 创建基础Put操作
            .condition( // 添加条件
                ConditionBuilder.putIf( // 使用PutIf条件
                        ConditionBuilder.column(COLUMN_NAME_1).isEqualToInt(INT_VALUE_1)) // 条件：COLUMN_NAME_1列等于INT_VALUE_1
                    .build()) // 构建条件表达式
            .build(); // 构建Put操作

    // Act & Assert // 执行并断言阶段：验证是否抛出NoMutationException
    assertThatThrownBy(() -> partition.applyPut(put, metadata)) // 验证调用applyPut方法时抛出异常
        .isInstanceOf(NoMutationException.class); // 验证抛出的异常类型为NoMutationException
  }

  @Test // 标记为测试方法
  public void applyDelete_WithoutConditionAndRecordExists_ShouldRemoveRecord() throws Exception { // 测试方法：验证无条件的Delete操作在记录存在时能删除记录
    // Arrange // 准备阶段：创建包含一条记录的分区对象和Delete操作
    Map<String, ObjectStorageRecord> records = new HashMap<>(); // 创建记录映射
    String recordId = // 构建记录ID
        PARTITION_KEY_VALUE + ObjectStorageUtils.CONCATENATED_KEY_DELIMITER + CLUSTERING_KEY_VALUE; // 使用分隔符连接分区键和聚类键值
    records.put(recordId, createRecord(recordId, INT_VALUE_1)); // 将记录放入映射
    ObjectStoragePartition partition = createObjectStoragePartition(records); // 创建包含记录的分区对象
    Delete delete = createDelete(); // 创建Delete操作对象

    // Act // 执行阶段：调用applyDelete方法删除记录
    partition.applyDelete(delete, metadata); // 将Delete操作应用到分区

    // Assert // 断言阶段：验证记录是否被删除
    assertThat(partition.isEmpty()).isTrue(); // 验证分区为空（记录已被删除）
  }

  @Test // 标记为测试方法
  public void applyDelete_WithoutConditionAndRecordDoesNotExist_ShouldDoNothing() throws Exception { // 测试方法：验证无条件的Delete操作在记录不存在时不做任何操作
    // Arrange // 准备阶段：创建空的分区对象和Delete操作
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建空的分区对象
    Delete delete = createDelete(); // 创建Delete操作对象

    // Act // 执行阶段：调用applyDelete方法
    partition.applyDelete(delete, metadata); // 将Delete操作应用到分区

    // Assert // 断言阶段：验证分区仍为空
    assertThat(partition.isEmpty()).isTrue(); // 验证分区仍为空（没有异常）
  }

  @Test // 标记为测试方法
  public void applyDelete_WithDeleteIfExistsAndRecordExists_ShouldRemoveRecord() throws Exception { // 测试方法：验证DeleteIfExists条件在记录存在时能删除记录
    // Arrange // 准备阶段：创建包含一条记录的分区对象和带DeleteIfExists条件的Delete操作
    Map<String, ObjectStorageRecord> records = new HashMap<>(); // 创建记录映射
    String recordId = // 构建记录ID
        PARTITION_KEY_VALUE + ObjectStorageUtils.CONCATENATED_KEY_DELIMITER + CLUSTERING_KEY_VALUE; // 使用分隔符连接分区键和聚类键值
    records.put(recordId, createRecord(recordId, INT_VALUE_1)); // 将记录放入映射
    ObjectStoragePartition partition = createObjectStoragePartition(records); // 创建包含记录的分区对象
    Delete delete = // 创建DeleteIfExists条件的Delete操作
        Delete.newBuilder(createDelete()).condition(ConditionBuilder.deleteIfExists()).build(); // 使用构建器创建DeleteIfExists条件的Delete操作

    // Act // 执行阶段：调用applyDelete方法删除记录
    partition.applyDelete(delete, metadata); // 将DeleteIfExists条件的Delete操作应用到分区

    // Assert // 断言阶段：验证记录是否被删除
    assertThat(partition.isEmpty()).isTrue(); // 验证分区为空（记录已被删除）
  }

  @Test // 标记为测试方法
  public void applyDelete_WithDeleteIfExistsAndRecordDoesNotExist_ShouldThrowNoMutationException() { // 测试方法：验证DeleteIfExists条件在记录不存在时抛出NoMutationException
    // Arrange // 准备阶段：创建空的分区对象和带DeleteIfExists条件的Delete操作
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建空的分区对象
    Delete delete = // 创建DeleteIfExists条件的Delete操作
        Delete.newBuilder(createDelete()).condition(ConditionBuilder.deleteIfExists()).build(); // 使用构建器创建DeleteIfExists条件的Delete操作

    // Act & Assert // 执行并断言阶段：验证是否抛出NoMutationException
    assertThatThrownBy(() -> partition.applyDelete(delete, metadata)) // 验证调用applyDelete方法时抛出异常
        .isInstanceOf(NoMutationException.class); // 验证抛出的异常类型为NoMutationException
  }

  @Test // 标记为测试方法
  public void applyDelete_WithDeleteIfAndConditionMatches_ShouldRemoveRecord() throws Exception { // 测试方法：验证DeleteIf条件在匹配时能删除记录
    // Arrange // 准备阶段：创建包含一条记录的分区对象和带DeleteIf条件的Delete操作
    Map<String, ObjectStorageRecord> records = new HashMap<>(); // 创建记录映射
    String recordId = // 构建记录ID
        PARTITION_KEY_VALUE + ObjectStorageUtils.CONCATENATED_KEY_DELIMITER + CLUSTERING_KEY_VALUE; // 使用分隔符连接分区键和聚类键值
    records.put(recordId, createRecord(recordId, INT_VALUE_1)); // 将记录（值为INT_VALUE_1）放入映射
    ObjectStoragePartition partition = createObjectStoragePartition(records); // 创建包含记录的分区对象
    Delete delete = // 创建DeleteIf条件的Delete操作，条件为COLUMN_NAME_1等于INT_VALUE_1
        Delete.newBuilder(createDelete()) // 创建基础Delete操作
            .condition( // 添加条件
                ConditionBuilder.deleteIf( // 使用DeleteIf条件
                        ConditionBuilder.column(COLUMN_NAME_1).isEqualToInt(INT_VALUE_1)) // 条件：COLUMN_NAME_1列等于INT_VALUE_1
                    .build()) // 构建条件表达式
            .build(); // 构建Delete操作

    // Act // 执行阶段：调用applyDelete方法删除记录
    partition.applyDelete(delete, metadata); // 将DeleteIf条件的Delete操作应用到分区

    // Assert // 断言阶段：验证记录是否被删除
    assertThat(partition.isEmpty()).isTrue(); // 验证分区为空（记录已被删除）
  }

  @Test // 标记为测试方法
  public void applyDelete_WithDeleteIfAndConditionDoesNotMatch_ShouldThrowNoMutationException() { // 测试方法：验证DeleteIf条件在不匹配时抛出NoMutationException
    // Arrange // 准备阶段：创建包含一条记录的分区对象和带DeleteIf条件的Delete操作（条件不匹配）
    Map<String, ObjectStorageRecord> records = new HashMap<>(); // 创建记录映射
    String recordId = // 构建记录ID
        PARTITION_KEY_VALUE + ObjectStorageUtils.CONCATENATED_KEY_DELIMITER + CLUSTERING_KEY_VALUE; // 使用分隔符连接分区键和聚类键值
    records.put(recordId, createRecord(recordId, INT_VALUE_1)); // 将记录（值为INT_VALUE_1）放入映射
    ObjectStoragePartition partition = createObjectStoragePartition(records); // 创建包含记录的分区对象
    Delete delete = // 创建DeleteIf条件的Delete操作，条件为COLUMN_NAME_1等于INT_VALUE_2（不匹配）
        Delete.newBuilder(createDelete()) // 创建基础Delete操作
            .condition( // 添加条件
                ConditionBuilder.deleteIf( // 使用DeleteIf条件
                        ConditionBuilder.column(COLUMN_NAME_1).isEqualToInt(INT_VALUE_2)) // 条件：COLUMN_NAME_1列等于INT_VALUE_2（不匹配）
                    .build()) // 构建条件表达式
            .build(); // 构建Delete操作

    // Act & Assert // 执行并断言阶段：验证是否抛出NoMutationException
    assertThatThrownBy(() -> partition.applyDelete(delete, metadata)) // 验证调用applyDelete方法时抛出异常
        .isInstanceOf(NoMutationException.class); // 验证抛出的异常类型为NoMutationException
  }

  @Test // 标记为测试方法
  public void applyDelete_WithDeleteIfAndRecordDoesNotExist_ShouldThrowNoMutationException() { // 测试方法：验证DeleteIf条件在记录不存在时抛出NoMutationException
    // Arrange // 准备阶段：创建空的分区对象和带DeleteIf条件的Delete操作
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建空的分区对象
    Delete delete = // 创建DeleteIf条件的Delete操作
        Delete.newBuilder(createDelete()) // 创建基础Delete操作
            .condition( // 添加条件
                ConditionBuilder.deleteIf( // 使用DeleteIf条件
                        ConditionBuilder.column(COLUMN_NAME_1).isEqualToInt(INT_VALUE_1)) // 条件：COLUMN_NAME_1列等于INT_VALUE_1
                    .build()) // 构建条件表达式
            .build(); // 构建Delete操作

    // Act & Assert // 执行并断言阶段：验证是否抛出NoMutationException
    assertThatThrownBy(() -> partition.applyDelete(delete, metadata)) // 验证调用applyDelete方法时抛出异常
        .isInstanceOf(NoMutationException.class); // 验证抛出的异常类型为NoMutationException
  }

  private ObjectStoragePartition createObjectStoragePartition( // 私有辅助方法：创建ObjectStoragePartition对象
      Map<String, ObjectStorageRecord> records) { // 参数：记录映射
    return new ObjectStoragePartition(records); // 返回：使用给定记录映射创建的ObjectStoragePartition对象
  }

  private ObjectStorageRecord createRecord(String recordId, int value) { // 私有辅助方法：创建测试用的ObjectStorageRecord对象
    Map<String, Object> values = new HashMap<>(); // 创建值映射
    values.put(COLUMN_NAME_1, value); // 添加COLUMN_NAME_1列的值
    values.put(COLUMN_NAME_2, INT_VALUE_2); // 添加COLUMN_NAME_2列的值
    return ObjectStorageRecord.newBuilder() // 使用构建器创建ObjectStorageRecord对象
        .id(recordId) // 设置记录ID
        .partitionKey(Collections.singletonMap(PARTITION_KEY_NAME, PARTITION_KEY_VALUE)) // 设置分区键
        .clusteringKey(Collections.singletonMap(CLUSTERING_KEY_NAME, CLUSTERING_KEY_VALUE)) // 设置聚类键
        .values(values) // 设置列值
        .build(); // 构建并返回记录对象
  }

  private Put createPut(int value1) { // 私有辅助方法：创建测试用的Put操作对象
    return Put.newBuilder() // 使用构建器创建Put操作
        .namespace(NAMESPACE) // 设置命名空间
        .table(TABLE) // 设置表名
        .partitionKey(Key.ofText(PARTITION_KEY_NAME, PARTITION_KEY_VALUE)) // 设置分区键
        .clusteringKey( // 设置聚类键
            Key.ofText(CLUSTERING_KEY_NAME, ObjectStoragePartitionTest.CLUSTERING_KEY_VALUE)) // 使用类常量设置聚类键
        .intValue(COLUMN_NAME_1, value1) // 设置COLUMN_NAME_1列的整数值
        .intValue(COLUMN_NAME_2, ObjectStoragePartitionTest.INT_VALUE_2) // 设置COLUMN_NAME_2列的整数值
        .build(); // 构建并返回Put操作对象
  }

  private Delete createDelete() { // 私有辅助方法：创建测试用的Delete操作对象
    return Delete.newBuilder() // 使用构建器创建Delete操作
        .namespace(NAMESPACE) // 设置命名空间
        .table(TABLE) // 设置表名
        .partitionKey(Key.ofText(PARTITION_KEY_NAME, PARTITION_KEY_VALUE)) // 设置分区键
        .clusteringKey( // 设置聚类键
            Key.ofText(CLUSTERING_KEY_NAME, ObjectStoragePartitionTest.CLUSTERING_KEY_VALUE)) // 使用类常量设置聚类键
        .build(); // 构建并返回Delete操作对象
  }

  @Test // 标记为测试方法
  public void areConditionsMet_WithEqConditionAndSameValue_ShouldReturnTrue() { // 测试方法：验证相等条件在值相同时返回true
    // Arrange // 准备阶段：创建分区对象、记录和相等条件
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建空的分区对象
    ObjectStorageRecord record = createRecordForConditionTest(INT_VALUE_1); // 创建测试记录（值为INT_VALUE_1）
    ConditionalExpression condition = // 创建相等条件：COLUMN_NAME_1列等于INT_VALUE_1
        ConditionBuilder.column(COLUMN_NAME_1).isEqualToInt(INT_VALUE_1); // 使用条件构建器创建等于条件

    // Act // 执行阶段：调用areConditionsMet方法检查条件
    boolean result = // 检查条件是否满足
        partition.areConditionsMet(record, Collections.singletonList(condition), metadata); // 调用areConditionsMet方法

    // Assert // 断言阶段：验证结果
    assertThat(result).isTrue(); // 验证返回true（条件满足）
  }

  @Test // 标记为测试方法
  public void areConditionsMet_WithEqConditionAndDifferentValue_ShouldReturnFalse() { // 测试方法：验证相等条件在值不同时返回false
    // Arrange // 准备阶段：创建分区对象、记录和不相等的相等条件
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建空的分区对象
    ObjectStorageRecord record = createRecordForConditionTest(INT_VALUE_1); // 创建测试记录（值为INT_VALUE_1）
    ConditionalExpression condition = // 创建相等条件：COLUMN_NAME_1列等于INT_VALUE_2（不匹配）
        ConditionBuilder.column(COLUMN_NAME_1).isEqualToInt(INT_VALUE_2); // 使用条件构建器创建等于条件

    // Act // 执行阶段：调用areConditionsMet方法检查条件
    boolean result = // 检查条件是否满足
        partition.areConditionsMet(record, Collections.singletonList(condition), metadata); // 调用areConditionsMet方法

    // Assert // 断言阶段：验证结果
    assertThat(result).isFalse(); // 验证返回false（条件不满足）
  }

  @Test // 标记为测试方法
  public void areConditionsMet_WithEqConditionAndNullValue_ShouldReturnFalse() { // 测试方法：验证相等条件在值为null时返回false
    // Arrange // 准备阶段：创建分区对象、包含null的记录和相等条件
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建空的分区对象
    ObjectStorageRecord record = createRecordForConditionTestWithNull(); // 创建测试记录（值为null）
    ConditionalExpression condition = // 创建相等条件：COLUMN_NAME_1列等于INT_VALUE_1
        ConditionBuilder.column(COLUMN_NAME_1).isEqualToInt(INT_VALUE_1); // 使用条件构建器创建等于条件

    // Act // 执行阶段：调用areConditionsMet方法检查条件
    boolean result = // 检查条件是否满足
        partition.areConditionsMet(record, Collections.singletonList(condition), metadata); // 调用areConditionsMet方法

    // Assert // 断言阶段：验证结果
    assertThat(result).isFalse(); // 验证返回false（null不等于任何值）
  }

  @Test // 标记为测试方法
  public void areConditionsMet_WithNeConditionAndDifferentValue_ShouldReturnTrue() { // 测试方法：验证不等条件在值不同时返回true
    // Arrange // 准备阶段：创建分区对象、记录和不等条件
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建空的分区对象
    ObjectStorageRecord record = createRecordForConditionTest(INT_VALUE_1); // 创建测试记录（值为INT_VALUE_1）
    ConditionalExpression condition = // 创建不等条件：COLUMN_NAME_1列不等于INT_VALUE_2
        ConditionBuilder.column(COLUMN_NAME_1).isNotEqualToInt(INT_VALUE_2); // 使用条件构建器创建不等于条件

    // Act // 执行阶段：调用areConditionsMet方法检查条件
    boolean result = // 检查条件是否满足
        partition.areConditionsMet(record, Collections.singletonList(condition), metadata); // 调用areConditionsMet方法

    // Assert // 断言阶段：验证结果
    assertThat(result).isTrue(); // 验证返回true（条件满足）
  }

  @Test // 标记为测试方法
  public void areConditionsMet_WithNeConditionAndSameValue_ShouldReturnFalse() { // 测试方法：验证不等条件在值相同时返回false
    // Arrange // 准备阶段：创建分区对象、记录和不相等的不等条件
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建空的分区对象
    ObjectStorageRecord record = createRecordForConditionTest(INT_VALUE_1); // 创建测试记录（值为INT_VALUE_1）
    ConditionalExpression condition = // 创建不等条件：COLUMN_NAME_1列不等于INT_VALUE_1（不匹配）
        ConditionBuilder.column(COLUMN_NAME_1).isNotEqualToInt(INT_VALUE_1); // 使用条件构建器创建不等于条件

    // Act // 执行阶段：调用areConditionsMet方法检查条件
    boolean result = // 检查条件是否满足
        partition.areConditionsMet(record, Collections.singletonList(condition), metadata); // 调用areConditionsMet方法

    // Assert // 断言阶段：验证结果
    assertThat(result).isFalse(); // 验证返回false（条件不满足）
  }

  @Test // 标记为测试方法
  public void areConditionsMet_WithGtConditionAndGreaterValue_ShouldReturnTrue() { // 测试方法：验证大于条件在值更大时返回true
    // Arrange // 准备阶段：创建分区对象、记录和大于条件
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建空的分区对象
    ObjectStorageRecord record = createRecordForConditionTest(INT_VALUE_2); // 创建测试记录（值为INT_VALUE_2）
    ConditionalExpression condition = // 创建大于条件：COLUMN_NAME_1列大于INT_VALUE_1
        ConditionBuilder.column(COLUMN_NAME_1).isGreaterThanInt(INT_VALUE_1); // 使用条件构建器创建大于条件

    // Act // 执行阶段：调用areConditionsMet方法检查条件
    boolean result = // 检查条件是否满足
        partition.areConditionsMet(record, Collections.singletonList(condition), metadata); // 调用areConditionsMet方法

    // Assert // 断言阶段：验证结果
    assertThat(result).isTrue(); // 验证返回true（20 > 10，条件满足）
  }

  @Test // 标记为测试方法
  public void areConditionsMet_WithGtConditionAndSameValue_ShouldReturnFalse() { // 测试方法：验证大于条件在值相同时返回false
    // Arrange // 准备阶段：创建分区对象、记录和不相等的大于条件
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建空的分区对象
    ObjectStorageRecord record = createRecordForConditionTest(INT_VALUE_1); // 创建测试记录（值为INT_VALUE_1）
    ConditionalExpression condition = // 创建大于条件：COLUMN_NAME_1列大于INT_VALUE_1（不匹配）
        ConditionBuilder.column(COLUMN_NAME_1).isGreaterThanInt(INT_VALUE_1); // 使用条件构建器创建大于条件

    // Act // 执行阶段：调用areConditionsMet方法检查条件
    boolean result = // 检查条件是否满足
        partition.areConditionsMet(record, Collections.singletonList(condition), metadata); // 调用areConditionsMet方法

    // Assert // 断言阶段：验证结果
    assertThat(result).isFalse(); // 验证返回false（10不大于10，条件不满足）
  }

  @Test // 标记为测试方法
  public void areConditionsMet_WithGteConditionAndGreaterValue_ShouldReturnTrue() { // 测试方法：验证大于等于条件在值更大时返回true
    // Arrange // 准备阶段：创建分区对象、记录和大于等于条件
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建空的分区对象
    ObjectStorageRecord record = createRecordForConditionTest(INT_VALUE_2); // 创建测试记录（值为INT_VALUE_2）
    ConditionalExpression condition = // 创建大于等于条件：COLUMN_NAME_1列大于等于INT_VALUE_1
        ConditionBuilder.column(COLUMN_NAME_1).isGreaterThanOrEqualToInt(INT_VALUE_1); // 使用条件构建器创建大于等于条件

    // Act // 执行阶段：调用areConditionsMet方法检查条件
    boolean result = // 检查条件是否满足
        partition.areConditionsMet(record, Collections.singletonList(condition), metadata); // 调用areConditionsMet方法

    // Assert // 断言阶段：验证结果
    assertThat(result).isTrue(); // 验证返回true（20 >= 10，条件满足）
  }

  @Test // 标记为测试方法
  public void areConditionsMet_WithGteConditionAndSameValue_ShouldReturnTrue() { // 测试方法：验证大于等于条件在值相同时返回true
    // Arrange // 准备阶段：创建分区对象、记录和相等的大于等于条件
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建空的分区对象
    ObjectStorageRecord record = createRecordForConditionTest(INT_VALUE_1); // 创建测试记录（值为INT_VALUE_1）
    ConditionalExpression condition = // 创建大于等于条件：COLUMN_NAME_1列大于等于INT_VALUE_1
        ConditionBuilder.column(COLUMN_NAME_1).isGreaterThanOrEqualToInt(INT_VALUE_1); // 使用条件构建器创建大于等于条件

    // Act // 执行阶段：调用areConditionsMet方法检查条件
    boolean result = // 检查条件是否满足
        partition.areConditionsMet(record, Collections.singletonList(condition), metadata); // 调用areConditionsMet方法

    // Assert // 断言阶段：验证结果
    assertThat(result).isTrue(); // 验证返回true（10 >= 10，条件满足）
  }

  @Test // 标记为测试方法
  public void areConditionsMet_WithGteConditionAndSmallerValue_ShouldReturnFalse() { // 测试方法：验证大于等于条件在值更小时返回false
    // Arrange // 准备阶段：创建分区对象、记录和不相等的大于等于条件
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建空的分区对象
    ObjectStorageRecord record = createRecordForConditionTest(INT_VALUE_1); // 创建测试记录（值为INT_VALUE_1）
    ConditionalExpression condition = // 创建大于等于条件：COLUMN_NAME_1列大于等于INT_VALUE_2（不匹配）
        ConditionBuilder.column(COLUMN_NAME_1).isGreaterThanOrEqualToInt(INT_VALUE_2); // 使用条件构建器创建大于等于条件

    // Act // 执行阶段：调用areConditionsMet方法检查条件
    boolean result = // 检查条件是否满足
        partition.areConditionsMet(record, Collections.singletonList(condition), metadata); // 调用areConditionsMet方法

    // Assert // 断言阶段：验证结果
    assertThat(result).isFalse(); // 验证返回false（10不大于等于20，条件不满足）
  }

  @Test // 标记为测试方法
  public void areConditionsMet_WithLtConditionAndSmallerValue_ShouldReturnTrue() { // 测试方法：验证小于条件在值更小时返回true
    // Arrange // 准备阶段：创建分区对象、记录和小于条件
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建空的分区对象
    ObjectStorageRecord record = createRecordForConditionTest(INT_VALUE_1); // 创建测试记录（值为INT_VALUE_1）
    ConditionalExpression condition = // 创建小于条件：COLUMN_NAME_1列小于INT_VALUE_2
        ConditionBuilder.column(COLUMN_NAME_1).isLessThanInt(INT_VALUE_2); // 使用条件构建器创建小于条件

    // Act // 执行阶段：调用areConditionsMet方法检查条件
    boolean result = // 检查条件是否满足
        partition.areConditionsMet(record, Collections.singletonList(condition), metadata); // 调用areConditionsMet方法

    // Assert // 断言阶段：验证结果
    assertThat(result).isTrue(); // 验证返回true（10 < 20，条件满足）
  }

  @Test // 标记为测试方法
  public void areConditionsMet_WithLtConditionAndSameValue_ShouldReturnFalse() { // 测试方法：验证小于条件在值相同时返回false
    // Arrange // 准备阶段：创建分区对象、记录和不相等的小于条件
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建空的分区对象
    ObjectStorageRecord record = createRecordForConditionTest(INT_VALUE_1); // 创建测试记录（值为INT_VALUE_1）
    ConditionalExpression condition = // 创建小于条件：COLUMN_NAME_1列小于INT_VALUE_1（不匹配）
        ConditionBuilder.column(COLUMN_NAME_1).isLessThanInt(INT_VALUE_1); // 使用条件构建器创建小于条件

    // Act // 执行阶段：调用areConditionsMet方法检查条件
    boolean result = // 检查条件是否满足
        partition.areConditionsMet(record, Collections.singletonList(condition), metadata); // 调用areConditionsMet方法

    // Assert // 断言阶段：验证结果
    assertThat(result).isFalse(); // 验证返回false（10不小于10，条件不满足）
  }

  @Test // 标记为测试方法
  public void areConditionsMet_WithLteConditionAndSmallerValue_ShouldReturnTrue() { // 测试方法：验证小于等于条件在值更小时返回true
    // Arrange // 准备阶段：创建分区对象、记录和小于等于条件
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建空的分区对象
    ObjectStorageRecord record = createRecordForConditionTest(INT_VALUE_1); // 创建测试记录（值为INT_VALUE_1）
    ConditionalExpression condition = // 创建小于等于条件：COLUMN_NAME_1列小于等于INT_VALUE_2
        ConditionBuilder.column(COLUMN_NAME_1).isLessThanOrEqualToInt(INT_VALUE_2); // 使用条件构建器创建小于等于条件

    // Act // 执行阶段：调用areConditionsMet方法检查条件
    boolean result = // 检查条件是否满足
        partition.areConditionsMet(record, Collections.singletonList(condition), metadata); // 调用areConditionsMet方法

    // Assert // 断言阶段：验证结果
    assertThat(result).isTrue(); // 验证返回true（10 <= 20，条件满足）
  }

  @Test // 标记为测试方法
  public void areConditionsMet_WithLteConditionAndSameValue_ShouldReturnTrue() { // 测试方法：验证小于等于条件在值相同时返回true
    // Arrange // 准备阶段：创建分区对象、记录和相等的小于等于条件
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建空的分区对象
    ObjectStorageRecord record = createRecordForConditionTest(INT_VALUE_1); // 创建测试记录（值为INT_VALUE_1）
    ConditionalExpression condition = // 创建小于等于条件：COLUMN_NAME_1列小于等于INT_VALUE_1
        ConditionBuilder.column(COLUMN_NAME_1).isLessThanOrEqualToInt(INT_VALUE_1); // 使用条件构建器创建小于等于条件

    // Act // 执行阶段：调用areConditionsMet方法检查条件
    boolean result = // 检查条件是否满足
        partition.areConditionsMet(record, Collections.singletonList(condition), metadata); // 调用areConditionsMet方法

    // Assert // 断言阶段：验证结果
    assertThat(result).isTrue(); // 验证返回true（10 <= 10，条件满足）
  }

  @Test // 标记为测试方法
  public void areConditionsMet_WithLteConditionAndGreaterValue_ShouldReturnFalse() { // 测试方法：验证小于等于条件在值更大时返回false
    // Arrange // 准备阶段：创建分区对象、记录和不相等的小于等于条件
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建空的分区对象
    ObjectStorageRecord record = createRecordForConditionTest(INT_VALUE_2); // 创建测试记录（值为INT_VALUE_2）
    ConditionalExpression condition = // 创建小于等于条件：COLUMN_NAME_1列小于等于INT_VALUE_1（不匹配）
        ConditionBuilder.column(COLUMN_NAME_1).isLessThanOrEqualToInt(INT_VALUE_1); // 使用条件构建器创建小于等于条件

    // Act // 执行阶段：调用areConditionsMet方法检查条件
    boolean result = // 检查条件是否满足
        partition.areConditionsMet(record, Collections.singletonList(condition), metadata); // 调用areConditionsMet方法

    // Assert // 断言阶段：验证结果
    assertThat(result).isFalse(); // 验证返回false（20不小于等于10，条件不满足）
  }

  @Test // 标记为测试方法
  public void areConditionsMet_WithIsNullConditionAndNullValue_ShouldReturnTrue() { // 测试方法：验证IsNull条件在值为null时返回true
    // Arrange // 准备阶段：创建分区对象、包含null的记录和IsNull条件
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建空的分区对象
    ObjectStorageRecord record = createRecordForConditionTestWithNull(); // 创建测试记录（值为null）
    ConditionalExpression condition = // 创建IsNull条件：COLUMN_NAME_1列为null
        ConditionBuilder.column(COLUMN_NAME_1).isNullInt(); // 使用条件构建器创建IsNull条件

    // Act // 执行阶段：调用areConditionsMet方法检查条件
    boolean result = // 检查条件是否满足
        partition.areConditionsMet(record, Collections.singletonList(condition), metadata); // 调用areConditionsMet方法

    // Assert // 断言阶段：验证结果
    assertThat(result).isTrue(); // 验证返回true（值为null，条件满足）
  }

  @Test // 标记为测试方法
  public void areConditionsMet_WithIsNullConditionAndNonNullValue_ShouldReturnFalse() { // 测试方法：验证IsNull条件在值非null时返回false
    // Arrange // 准备阶段：创建分区对象、非null记录和IsNull条件
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建空的分区对象
    ObjectStorageRecord record = createRecordForConditionTest(INT_VALUE_1); // 创建测试记录（值为INT_VALUE_1）
    ConditionalExpression condition = // 创建IsNull条件：COLUMN_NAME_1列为null
        ConditionBuilder.column(COLUMN_NAME_1).isNullInt(); // 使用条件构建器创建IsNull条件

    // Act // 执行阶段：调用areConditionsMet方法检查条件
    boolean result = // 检查条件是否满足
        partition.areConditionsMet(record, Collections.singletonList(condition), metadata); // 调用areConditionsMet方法

    // Assert // 断言阶段：验证结果
    assertThat(result).isFalse(); // 验证返回false（值非null，条件不满足）
  }

  @Test // 标记为测试方法
  public void areConditionsMet_WithIsNotNullConditionAndNonNullValue_ShouldReturnTrue() { // 测试方法：验证IsNotNull条件在值非null时返回true
    // Arrange // 准备阶段：创建分区对象、非null记录和IsNotNull条件
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建空的分区对象
    ObjectStorageRecord record = createRecordForConditionTest(INT_VALUE_1); // 创建测试记录（值为INT_VALUE_1）
    ConditionalExpression condition = // 创建IsNotNull条件：COLUMN_NAME_1列非null
        ConditionBuilder.column(COLUMN_NAME_1).isNotNullInt(); // 使用条件构建器创建IsNotNull条件

    // Act // 执行阶段：调用areConditionsMet方法检查条件
    boolean result = // 检查条件是否满足
        partition.areConditionsMet(record, Collections.singletonList(condition), metadata); // 调用areConditionsMet方法

    // Assert // 断言阶段：验证结果
    assertThat(result).isTrue(); // 验证返回true（值非null，条件满足）
  }

  @Test // 标记为测试方法
  public void areConditionsMet_WithIsNotNullConditionAndNullValue_ShouldReturnFalse() { // 测试方法：验证IsNotNull条件在值为null时返回false
    // Arrange // 准备阶段：创建分区对象、包含null的记录和IsNotNull条件
    ObjectStoragePartition partition = createObjectStoragePartition(new HashMap<>()); // 创建空的分区对象
    ObjectStorageRecord record = createRecordForConditionTestWithNull(); // 创建测试记录（值为null）
    ConditionalExpression condition = // 创建IsNotNull条件：COLUMN_NAME_1列非null
        ConditionBuilder.column(COLUMN_NAME_1).isNotNullInt(); // 使用条件构建器创建IsNotNull条件

    // Act // 执行阶段：调用areConditionsMet方法检查条件
    boolean result = // 检查条件是否满足
        partition.areConditionsMet(record, Collections.singletonList(condition), metadata); // 调用areConditionsMet方法

    // Assert // 断言阶段：验证结果
    assertThat(result).isFalse(); // 验证返回false（值为null，条件不满足）
  }

  private ObjectStorageRecord createRecordForConditionTest(int value) { // 私有辅助方法：创建用于条件测试的记录对象
    return ObjectStorageRecord.newBuilder() // 使用构建器创建ObjectStorageRecord对象
        .id(RECORD_ID_1) // 设置记录ID
        .partitionKey(new HashMap<>()) // 设置空的分区键
        .clusteringKey(new HashMap<>()) // 设置空的聚类键
        .values(Collections.singletonMap(COLUMN_NAME_1, value)) // 设置列值映射（只包含一个列）
        .build(); // 构建并返回记录对象
  }

  private ObjectStorageRecord createRecordForConditionTestWithNull() { // 私有辅助方法：创建包含null值的条件测试记录对象
    return ObjectStorageRecord.newBuilder() // 使用构建器创建ObjectStorageRecord对象
        .id(RECORD_ID_1) // 设置记录ID
        .partitionKey(new HashMap<>()) // 设置空的分区键
        .clusteringKey(new HashMap<>()) // 设置空的聚类键
        .values(Collections.singletonMap(COLUMN_NAME_1, null)) // 设置列值映射（列值为null）
        .build(); // 构建并返回记录对象
  }
}