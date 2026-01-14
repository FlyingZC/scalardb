package com.scalar.db.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.Ordering;
import com.google.common.collect.Sets;
import com.scalar.db.api.ConditionalExpression.Operator;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.exception.storage.NoMutationException;
import com.scalar.db.io.BigIntColumn;
import com.scalar.db.io.BlobColumn;
import com.scalar.db.io.BooleanColumn;
import com.scalar.db.io.Column;
import com.scalar.db.io.DataType;
import com.scalar.db.io.DateColumn;
import com.scalar.db.io.DoubleColumn;
import com.scalar.db.io.FloatColumn;
import com.scalar.db.io.IntColumn;
import com.scalar.db.io.Key;
import com.scalar.db.io.TextColumn;
import com.scalar.db.io.TimeColumn;
import com.scalar.db.io.TimestampColumn;
import com.scalar.db.io.TimestampTZColumn;
import com.scalar.db.service.StorageFactory;
import com.scalar.db.util.TestUtils;
import edu.umd.cs.findbugs.annotations.Nullable;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.assertj.core.util.Lists;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public abstract class DistributedStorageConditionalMutationIntegrationTestBase { // 分布式存储条件变更操作集成测试基类，用于测试各种条件下的Put和Delete操作，包括单条件、多条件、存在性检查等场景
  private static final Logger logger =
      LoggerFactory.getLogger(DistributedStorageConditionalMutationIntegrationTestBase.class); // 日志记录器，用于记录测试过程中的信息和警告

  private static final String TEST_NAME = "storage_cond_mutation"; // 测试名称，用于标识条件变更测试
  private static final String NAMESPACE = "int_test_" + TEST_NAME; // 测试命名空间名称，用于隔离测试数据
  private static final String TABLE = "test_table"; // 测试表名称
  private static final String PARTITION_KEY = "pkey"; // 分区键列名
  private static final String COL_NAME1 = "c1"; // 第1个列名，用于存储Boolean类型数据
  private static final String COL_NAME2 = "c2"; // 第2个列名，用于存储Int类型数据
  private static final String COL_NAME3 = "c3"; // 第3个列名，用于存储BigInt类型数据
  private static final String COL_NAME4 = "c4"; // 第4个列名，用于存储Float类型数据
  private static final String COL_NAME5 = "c5"; // 第5个列名，用于存储Double类型数据
  private static final String COL_NAME6 = "c6"; // 第6个列名，用于存储Text类型数据
  private static final String COL_NAME7 = "c7"; // 第7个列名，用于存储Date类型数据
  private static final String COL_NAME8 = "c8"; // 第8个列名，用于存储Time类型数据
  private static final String COL_NAME9 = "c9"; // 第9个列名，用于存储TimestampTZ类型数据
  private static final String COL_NAME10 = "c10"; // 第10个列名，用于存储Timestamp类型数据
  private static final String COL_NAME11 = "c11"; // 第11个列名，用于存储Blob类型数据

  private static final int ATTEMPT_COUNT = 5; // 随机值测试的尝试次数
  private static final int THREAD_NUM = 10; // 并行测试的线程数

  private DistributedStorageAdmin admin; // 分布式存储管理器，用于创建和删除表和命名空间
  private DistributedStorage storage; // 分布式存储实例，用于执行数据操作
  private String namespace; // 当前测试使用的命名空间

  private long seed; // 随机数生成器的种子，用于保证测试的可重复性
  private ThreadLocal<Random> random; // 线程局部的随机数生成器，确保多线程环境下的随机性

  private List<OperatorAndDataType> operatorAndDataTypeList; // 操作符和数据类型组合列表，用于遍历测试各种条件

  private ExecutorService executorService; // 线程池执行器，用于并行执行测试用例

  @BeforeAll
  public void beforeAll() throws Exception { // 在所有测试方法执行前初始化测试环境，包括创建存储实例、创建表、初始化随机数生成器等
    initialize(TEST_NAME); // 初始化测试配置，子类可以重写此方法进行特定初始化
    StorageFactory factory = StorageFactory.create(getProperties(TEST_NAME)); // 根据测试配置创建存储工厂
    admin = factory.getStorageAdmin(); // 获取存储管理器实例
    namespace = getNamespace(); // 获取测试使用的命名空间
    createTable(); // 创建测试表
    storage = factory.getStorage(); // 获取存储实例
    seed = System.currentTimeMillis(); // 使用当前时间戳作为随机数种子
    System.out.println("The seed used in the conditional mutation integration test is " + seed); // 输出随机数种子，便于问题复现
    random = ThreadLocal.withInitial(Random::new); // 创建线程局部的随机数生成器
    operatorAndDataTypeList = getOperatorAndDataTypeListForTest(); // 获取用于测试的操作符和数据类型组合列表
    executorService = Executors.newFixedThreadPool(getThreadNum()); // 创建固定大小的线程池用于并行测试
  }

  protected void initialize(String testName) throws Exception {} // 初始化方法，子类可以重写以执行特定的初始化逻辑

  protected abstract Properties getProperties(String testName); // 抽象方法，子类必须实现以返回测试配置属性

  protected String getNamespace() { // 获取测试使用的命名空间名称
    return NAMESPACE;
  }

  protected int getThreadNum() { // 获取并行测试的线程数
    return THREAD_NUM;
  }

  private void createTable() throws ExecutionException { // 创建测试表，包含各种数据类型的列
    TableMetadata.Builder tableMetadata =
        TableMetadata.newBuilder()
            .addColumn(PARTITION_KEY, DataType.TEXT) // 添加分区键列
            .addColumn(COL_NAME1, DataType.BOOLEAN) // 添加Boolean类型列
            .addColumn(COL_NAME2, DataType.INT) // 添加Int类型列
            .addColumn(COL_NAME3, DataType.BIGINT) // 添加BigInt类型列
            .addColumn(COL_NAME4, DataType.FLOAT) // 添加Float类型列
            .addColumn(COL_NAME5, DataType.DOUBLE) // 添加Double类型列
            .addColumn(COL_NAME6, DataType.TEXT) // 添加Text类型列
            .addColumn(COL_NAME7, DataType.DATE) // 添加Date类型列
            .addColumn(COL_NAME8, DataType.TIME) // 添加Time类型列
            .addColumn(COL_NAME9, DataType.TIMESTAMPTZ) // 添加TimestampTZ类型列
            .addPartitionKey(PARTITION_KEY); // 设置分区键
    if (isTimestampTypeSupported()) { // 如果支持Timestamp类型
      tableMetadata.addColumn(COL_NAME10, DataType.TIMESTAMP); // 添加Timestamp类型列
    }
    if (isConditionOnBlobColumnSupported()) { // 如果支持Blob列的条件操作
      tableMetadata.addColumn(COL_NAME11, DataType.BLOB); // 添加Blob类型列
    }

    Map<String, String> options = getCreationOptions(); // 获取创建选项
    admin.createNamespace(namespace, true, options); // 创建命名空间，如果已存在则忽略
    admin.createTable(namespace, TABLE, tableMetadata.build(), true, options); // 创建表，如果已存在则忽略
  }

  protected Map<String, String> getCreationOptions() { // 获取创建表和命名空间的选项，子类可以重写以提供特定选项
    return Collections.emptyMap();
  }

  @BeforeEach
  public void setUp() throws Exception { // 在每个测试方法执行前清空表数据，确保测试之间的隔离
    admin.truncateTable(namespace, TABLE); // 清空表中的所有数据
  }

  @AfterAll
  public void afterAll() throws Exception { // 在所有测试方法执行后清理资源，包括删除表、关闭存储和管理器
    try {
      dropTable(); // 删除测试表
    } catch (Exception e) {
      logger.warn("Failed to drop table", e); // 记录删除表失败的警告
    }

    try {
      if (admin != null) { // 如果管理器不为空
        admin.close(); // 关闭存储管理器
      }
    } catch (Exception e) {
      logger.warn("Failed to close admin", e); // 记录关闭管理器失败的警告
    }

    try {
      if (storage != null) { // 如果存储实例不为空
        storage.close(); // 关闭存储实例
      }
    } catch (Exception e) {
      logger.warn("Failed to close storage", e); // 记录关闭存储失败的警告
    }
  }

  private void dropTable() throws ExecutionException { // 删除测试表和命名空间
    admin.dropTable(namespace, TABLE); // 删除表
    admin.dropNamespace(namespace); // 删除命名空间
  }

  protected List<OperatorAndDataType> getOperatorAndDataTypeListForTest() { // 获取用于测试的操作符和数据类型组合列表
    List<DataType> dataTypes = Lists.newArrayList(DataType.values()); // 获取所有数据类型
    if (!isTimestampTypeSupported()) { // 如果不支持Timestamp类型
      dataTypes.remove(DataType.TIMESTAMP); // 从列表中移除Timestamp类型
    }
    if (!isConditionOnBlobColumnSupported()) { // 如果不支持Blob列的条件操作
      dataTypes.remove(DataType.BLOB); // 从列表中移除Blob类型
    }

    List<OperatorAndDataType> ret = new ArrayList<>(); // 创建结果列表
    for (Operator operator : Operator.values()) { // 遍历所有操作符
      if (operator != Operator.LIKE && operator != Operator.NOT_LIKE) { // 排除LIKE和NOT_LIKE操作符
        for (DataType dataType : dataTypes) { // 遍历所有数据类型
          ret.add(new OperatorAndDataType(operator, dataType)); // 创建操作符和数据类型组合并添加到列表
        }
      }
    }
    return ret; // 返回操作符和数据类型组合列表
  }

  @Test
  public void put_withPutIfWithSingleCondition_shouldPutProperly() // 测试使用PutIf带单个条件的Put操作是否能正确执行
      throws java.util.concurrent.ExecutionException, InterruptedException {
    executeInParallel( // 并行执行测试
        (operator, dataType) -> { // 对每个操作符和数据类型组合执行测试
          put_withPutIfWithSingleConditionWithSameValue_shouldPutProperly(operator, dataType); // 测试使用相同值的单条件PutIf
          put_withPutIfWithSingleConditionWithRandomValue_shouldPutProperly(operator, dataType); // 测试使用随机值的单条件PutIf
          put_withPutIfWithInitialDataWithNullValuesWithSingleCondition_shouldPutProperly( // 测试初始数据为null值的单条件PutIf
              operator, dataType);
          put_withPutIfWithInitialDataWithoutValuesWithSingleCondition_shouldPutProperly( // 测试初始数据不包含值的单条件PutIf
              operator, dataType);
        });
  }

  private void put_withPutIfWithSingleConditionWithSameValue_shouldPutProperly( // 测试使用相同值的单条件PutIf操作
      Operator operator, DataType dataType) throws ExecutionException {
    // Arrange
    Map<String, Column<?>> initialData = putInitialDataWithRandomValues(operator, dataType); // 准备初始数据

    String columnName = getColumnName(dataType); // 获取列名
    Column<?> columnToCompare = initialData.get(columnName); // 获取要比较的列值

    MutationCondition condition =
        ConditionBuilder.putIf(buildConditionalExpression(columnToCompare, operator)).build(); // 构建条件表达式
    Put put =
        Put.newBuilder(preparePutWithRandomValues(operator, dataType)).condition(condition).build(); // 构建Put操作

    boolean shouldMutate = shouldMutate(initialData.get(columnName), columnToCompare, operator); // 判断是否应该执行变更

    // Act Assert
    put_withPutIf_shouldPutProperly( // 执行并验证PutIf操作
        initialData,
        put,
        shouldMutate,
        prepareGet(operator, dataType),
        description(initialData, put, columnToCompare, operator));
  }

  private void put_withPutIfWithSingleConditionWithRandomValue_shouldPutProperly( // 测试使用随机值的单条件PutIf操作
      Operator operator, DataType dataType) throws ExecutionException {
    for (int i = 0; i < ATTEMPT_COUNT; i++) { // 执行多次尝试以覆盖更多随机值情况
      // Arrange
      Map<String, Column<?>> initialData = putInitialDataWithRandomValues(operator, dataType); // 准备初始数据

      String columnName = getColumnName(dataType); // 获取列名
      Column<?> columnToCompare = getColumnWithRandomValue(random.get(), columnName, dataType); // 获取随机列值

      MutationCondition condition =
          ConditionBuilder.putIf(buildConditionalExpression(columnToCompare, operator)).build(); // 构建条件表达式
      Put put =
          Put.newBuilder(preparePutWithRandomValues(operator, dataType))
              .condition(condition)
              .build(); // 构建Put操作

      boolean shouldMutate = shouldMutate(initialData.get(columnName), columnToCompare, operator); // 判断是否应该执行变更

      // Act Assert
      put_withPutIf_shouldPutProperly( // 执行并验证PutIf操作
          initialData,
          put,
          shouldMutate,
          prepareGet(operator, dataType),
          description(initialData, put, columnToCompare, operator));
    }
  }

  private void put_withPutIfWithInitialDataWithNullValuesWithSingleCondition_shouldPutProperly( // 测试初始数据为null值的单条件PutIf操作
      Operator operator, DataType dataType) throws ExecutionException {
    // Arrange
    Map<String, Column<?>> initialData = putInitialDataWithNullValues(operator, dataType); // 准备初始数据，所有列值为null

    String columnName = getColumnName(dataType); // 获取列名
    Column<?> columnToCompare = getColumnWithRandomValue(random.get(), columnName, dataType); // 获取随机列值

    MutationCondition condition =
        ConditionBuilder.putIf(buildConditionalExpression(columnToCompare, operator)).build(); // 构建条件表达式
    Put put =
        Put.newBuilder(preparePutWithRandomValues(operator, dataType)).condition(condition).build(); // 构建Put操作

    boolean shouldMutate = shouldMutate(initialData.get(columnName), columnToCompare, operator); // 判断是否应该执行变更

    // Act Assert
    put_withPutIf_shouldPutProperly( // 执行并验证PutIf操作
        initialData,
        put,
        shouldMutate,
        prepareGet(operator, dataType),
        description(initialData, put, columnToCompare, operator));
  }

  private void put_withPutIfWithInitialDataWithoutValuesWithSingleCondition_shouldPutProperly( // 测试初始数据不包含值的单条件PutIf操作
      Operator operator, DataType dataType) throws ExecutionException {
    // Arrange
    Map<String, Column<?>> initialData = putInitialDataWithoutValues(operator, dataType); // 准备初始数据，不包含任何列值

    String columnName = getColumnName(dataType); // 获取列名
    Column<?> columnToCompare = getColumnWithRandomValue(random.get(), columnName, dataType); // 获取随机列值

    MutationCondition condition =
        ConditionBuilder.putIf(buildConditionalExpression(columnToCompare, operator)).build(); // 构建条件表达式
    Put put =
        Put.newBuilder(preparePutWithRandomValues(operator, dataType)).condition(condition).build(); // 构建Put操作

    boolean shouldMutate = shouldMutate(initialData.get(columnName), columnToCompare, operator); // 判断是否应该执行变更

    // Act Assert
    put_withPutIf_shouldPutProperly( // 执行并验证PutIf操作
        initialData,
        put,
        shouldMutate,
        prepareGet(operator, dataType),
        description(initialData, put, columnToCompare, operator));
  }

  @Test
  public void put_withPutIfWithMultipleConditions_shouldPutProperly() // 测试使用PutIf带多个条件的Put操作是否能正确执行
      throws java.util.concurrent.ExecutionException, InterruptedException {
    executeInParallel( // 并行执行测试
        (firstOperator, firstDataType, secondOperator, secondDataType) -> { // 对每对操作符和数据类型组合执行测试
          put_withPutIfWithMultipleConditionsWithSameValue_shouldPutProperly( // 测试使用相同值的多条件PutIf
              firstOperator, firstDataType, secondOperator, secondDataType);
          put_withPutIfWithMultipleConditionsWithRandomValue_shouldPutProperly( // 测试使用随机值的多条件PutIf
              firstOperator, firstDataType, secondOperator, secondDataType);
          put_withPutIfWithInitialDataWithNullValuesWithMultipleConditions_shouldPutProperly( // 测试初始数据为null值的多条件PutIf
              firstOperator, firstDataType, secondOperator, secondDataType);
          put_withPutIfWithInitialDataWithoutValuesWithMultipleConditions_shouldPutProperly( // 测试初始数据不包含值的多条件PutIf
              firstOperator, firstDataType, secondOperator, secondDataType);
        });
  }

  private void put_withPutIfWithMultipleConditionsWithSameValue_shouldPutProperly( // 测试使用相同值的多条件PutIf操作
      Operator firstOperator,
      DataType firstDataType,
      Operator secondOperator,
      DataType secondDataType)
      throws ExecutionException {
    // Arrange
    Map<String, Column<?>> initialData =
        putInitialDataWithRandomValues(
            firstOperator, firstDataType, secondOperator, secondDataType); // 准备初始数据

    String firstColumnName = getColumnName(firstDataType); // 获取第一个列名
    Column<?> firstColumnToCompare = initialData.get(firstColumnName); // 获取第一个要比较的列值

    String secondColumnName = getColumnName(secondDataType); // 获取第二个列名
    Column<?> secondColumnToCompare = initialData.get(secondColumnName); // 获取第二个要比较的列值

    MutationCondition condition =
        ConditionBuilder.putIf(buildConditionalExpression(firstColumnToCompare, firstOperator))
            .and(buildConditionalExpression(secondColumnToCompare, secondOperator))
            .build(); // 构建多条件表达式，使用AND连接
    Put put =
        Put.newBuilder(
                preparePutWithRandomValues(
                    firstOperator, firstDataType, secondOperator, secondDataType))
            .condition(condition)
            .build(); // 构建Put操作

    boolean shouldMutate =
        shouldMutate(initialData.get(firstColumnName), firstColumnToCompare, firstOperator)
            && shouldMutate(
                initialData.get(secondColumnName), secondColumnToCompare, secondOperator); // 判断是否应该执行变更，两个条件都必须满足

    // Act Assert
    put_withPutIf_shouldPutProperly( // 执行并验证PutIf操作
        initialData,
        put,
        shouldMutate,
        prepareGet(firstOperator, firstDataType, secondOperator, secondDataType),
        description(
            initialData,
            put,
            firstColumnToCompare,
            firstOperator,
            secondColumnToCompare,
            secondOperator));
  }

  private void put_withPutIfWithMultipleConditionsWithRandomValue_shouldPutProperly( // 测试使用随机值的多条件PutIf操作
      Operator firstOperator,
      DataType firstDataType,
      Operator secondOperator,
      DataType secondDataType)
      throws ExecutionException {
    for (int i = 0; i < ATTEMPT_COUNT; i++) { // 执行多次尝试以覆盖更多随机值情况
      // Arrange
      Map<String, Column<?>> initialData =
          putInitialDataWithRandomValues(
              firstOperator, firstDataType, secondOperator, secondDataType); // 准备初始数据

      String firstColumnName = getColumnName(firstDataType); // 获取第一个列名
      Column<?> firstColumnToCompare =
          getColumnWithRandomValue(random.get(), firstColumnName, firstDataType); // 获取第一个随机列值

      String secondColumnName = getColumnName(secondDataType); // 获取第二个列名
      Column<?> secondColumnToCompare =
          getColumnWithRandomValue(random.get(), secondColumnName, secondDataType); // 获取第二个随机列值

      MutationCondition condition =
          ConditionBuilder.putIf(buildConditionalExpression(firstColumnToCompare, firstOperator))
              .and(buildConditionalExpression(secondColumnToCompare, secondOperator))
              .build(); // 构建多条件表达式，使用AND连接
      Put put =
          Put.newBuilder(
                  preparePutWithRandomValues(
                      firstOperator, firstDataType, secondOperator, secondDataType))
              .condition(condition)
              .build(); // 构建Put操作

      boolean shouldMutate =
          shouldMutate(initialData.get(firstColumnName), firstColumnToCompare, firstOperator)
              && shouldMutate(
                  initialData.get(secondColumnName), secondColumnToCompare, secondOperator); // 判断是否应该执行变更，两个条件都必须满足

      // Act Assert
      put_withPutIf_shouldPutProperly( // 执行并验证PutIf操作
          initialData,
          put,
          shouldMutate,
          prepareGet(firstOperator, firstDataType, secondOperator, secondDataType),
          description(
              initialData,
              put,
              firstColumnToCompare,
              firstOperator,
              secondColumnToCompare,
              secondOperator));
    }
  }

  private void put_withPutIfWithInitialDataWithNullValuesWithMultipleConditions_shouldPutProperly( // 测试初始数据为null值的多条件PutIf操作
      Operator firstOperator,
      DataType firstDataType,
      Operator secondOperator,
      DataType secondDataType)
      throws ExecutionException {
    // Arrange
    Map<String, Column<?>> initialData =
        putInitialDataWithNullValues(firstOperator, firstDataType, secondOperator, secondDataType); // 准备初始数据，所有列值为null

    String firstColumnName = getColumnName(firstDataType); // 获取第一个列名
    Column<?> firstColumnToCompare =
        getColumnWithRandomValue(random.get(), firstColumnName, firstDataType); // 获取第一个随机列值

    String secondColumnName = getColumnName(secondDataType); // 获取第二个列名
    Column<?> secondColumnToCompare =
        getColumnWithRandomValue(random.get(), secondColumnName, secondDataType); // 获取第二个随机列值

    MutationCondition condition =
        ConditionBuilder.putIf(buildConditionalExpression(firstColumnToCompare, firstOperator))
            .and(buildConditionalExpression(secondColumnToCompare, secondOperator))
            .build(); // 构建多条件表达式，使用AND连接
    Put put =
        Put.newBuilder(
                preparePutWithRandomValues(
                    firstOperator, firstDataType, secondOperator, secondDataType))
            .condition(condition)
            .build(); // 构建Put操作

    boolean shouldMutate =
        shouldMutate(initialData.get(firstColumnName), firstColumnToCompare, firstOperator)
            && shouldMutate(
                initialData.get(secondColumnName), secondColumnToCompare, secondOperator); // 判断是否应该执行变更，两个条件都必须满足

    // Act Assert
    put_withPutIf_shouldPutProperly( // 执行并验证PutIf操作
        initialData,
        put,
        shouldMutate,
        prepareGet(firstOperator, firstDataType, secondOperator, secondDataType),
        description(
            initialData,
            put,
            firstColumnToCompare,
            firstOperator,
            secondColumnToCompare,
            secondOperator));
  }

  private void put_withPutIfWithInitialDataWithoutValuesWithMultipleConditions_shouldPutProperly( // 测试初始数据不包含值的多条件PutIf操作
      Operator firstOperator,
      DataType firstDataType,
      Operator secondOperator,
      DataType secondDataType)
      throws ExecutionException {
    // Arrange
    Map<String, Column<?>> initialData =
        putInitialDataWithoutValues(firstOperator, firstDataType, secondOperator, secondDataType); // 准备初始数据，不包含任何列值

    String firstColumnName = getColumnName(firstDataType); // 获取第一个列名
    Column<?> firstColumnToCompare =
        getColumnWithRandomValue(random.get(), firstColumnName, firstDataType); // 获取第一个随机列值

    String secondColumnName = getColumnName(secondDataType); // 获取第二个列名
    Column<?> secondColumnToCompare =
        getColumnWithRandomValue(random.get(), secondColumnName, secondDataType); // 获取第二个随机列值

    MutationCondition condition =
        ConditionBuilder.putIf(buildConditionalExpression(firstColumnToCompare, firstOperator))
            .and(buildConditionalExpression(secondColumnToCompare, secondOperator))
            .build(); // 构建多条件表达式，使用AND连接
    Put put =
        Put.newBuilder(
                preparePutWithRandomValues(
                    firstOperator, firstDataType, secondOperator, secondDataType))
            .condition(condition)
            .build(); // 构建Put操作

    boolean shouldMutate =
        shouldMutate(initialData.get(firstColumnName), firstColumnToCompare, firstOperator)
            && shouldMutate(
                initialData.get(secondColumnName), secondColumnToCompare, secondOperator); // 判断是否应该执行变更，两个条件都必须满足

    // Act Assert
    put_withPutIf_shouldPutProperly( // 执行并验证PutIf操作
        initialData,
        put,
        shouldMutate,
        prepareGet(firstOperator, firstDataType, secondOperator, secondDataType),
        description(
            initialData,
            put,
            firstColumnToCompare,
            firstOperator,
            secondColumnToCompare,
            secondOperator));
  }

  private void put_withPutIf_shouldPutProperly( // 执行并验证PutIf操作的核心方法
      Map<String, Column<?>> initialData,
      Put put,
      boolean shouldMutate,
      Get get,
      String description)
      throws ExecutionException {
    Throwable thrown = catchThrowable(() -> storage.put(put)); // 执行Put操作并捕获可能的异常
    if (shouldMutate) { // 如果应该执行变更
      assertThat(thrown).describedAs(description).isNull(); // 验证没有抛出异常
    } else { // 如果不应该执行变更
      assertThat(thrown).describedAs(description).isInstanceOf(NoMutationException.class); // 验证抛出了NoMutationException异常
    }

    Optional<Result> result = storage.get(get); // 获取操作后的数据
    assertThat(result).describedAs(description).isPresent(); // 验证结果存在
    Set<String> columnNames =
        Sets.newHashSet(
            PARTITION_KEY,
            COL_NAME1,
            COL_NAME2,
            COL_NAME3,
            COL_NAME4,
            COL_NAME5,
            COL_NAME6,
            COL_NAME7,
            COL_NAME8,
            COL_NAME9); // 构建预期的列名集合
    if (isTimestampTypeSupported()) { // 如果支持Timestamp类型
      columnNames.add(COL_NAME10); // 添加Timestamp列名
    }
    if (isConditionOnBlobColumnSupported()) { // 如果支持Blob列的条件操作
      columnNames.add(COL_NAME11); // 添加Blob列名
    }
    assertThat(result.get().getContainedColumnNames())
        .describedAs(description)
        .isEqualTo(columnNames); // 验证结果包含的列名与预期一致

    Map<String, Column<?>> expected = shouldMutate ? put.getColumns() : initialData; // 根据是否执行变更确定预期的数据
    assertThat(result.get().isNull(COL_NAME1))
        .describedAs(description)
        .isEqualTo(expected.get(COL_NAME1).hasNullValue()); // 验证Boolean列的null状态
    assertThat(result.get().getBoolean(COL_NAME1))
        .describedAs(description)
        .isEqualTo(expected.get(COL_NAME1).getBooleanValue()); // 验证Boolean列的值
    assertThat(result.get().isNull(COL_NAME2))
        .describedAs(description)
        .isEqualTo(expected.get(COL_NAME2).hasNullValue()); // 验证Int列的null状态
    assertThat(result.get().getInt(COL_NAME2))
        .describedAs(description)
        .isEqualTo(expected.get(COL_NAME2).getIntValue()); // 验证Int列的值
    assertThat(result.get().isNull(COL_NAME3))
        .describedAs(description)
        .isEqualTo(expected.get(COL_NAME3).hasNullValue()); // 验证BigInt列的null状态
    assertThat(result.get().getBigInt(COL_NAME3))
        .describedAs(description)
        .isEqualTo(expected.get(COL_NAME3).getBigIntValue()); // 验证BigInt列的值
    assertThat(result.get().isNull(COL_NAME4))
        .describedAs(description)
        .isEqualTo(expected.get(COL_NAME4).hasNullValue()); // 验证Float列的null状态
    assertThat(result.get().getFloat(COL_NAME4))
        .describedAs(description)
        .isEqualTo(expected.get(COL_NAME4).getFloatValue()); // 验证Float列的值
    assertThat(result.get().isNull(COL_NAME5))
        .describedAs(description)
        .isEqualTo(expected.get(COL_NAME5).hasNullValue()); // 验证Double列的null状态
    assertThat(result.get().getDouble(COL_NAME5))
        .describedAs(description)
        .isEqualTo(expected.get(COL_NAME5).getDoubleValue()); // 验证Double列的值
    assertThat(result.get().getText(COL_NAME6))
        .describedAs(description)
        .isEqualTo(expected.get(COL_NAME6).getTextValue()); // 验证Text列的值
    assertThat(result.get().getDate(COL_NAME7))
        .describedAs(description)
        .isEqualTo(expected.get(COL_NAME7).getDateValue()); // 验证Date列的值
    assertThat(result.get().getTime(COL_NAME8))
        .describedAs(description)
        .isEqualTo(expected.get(COL_NAME8).getTimeValue()); // 验证Time列的值
    assertThat(result.get().getTimestampTZ(COL_NAME9))
        .describedAs(description)
        .isEqualTo(expected.get(COL_NAME9).getTimestampTZValue()); // 验证TimestampTZ列的值
    if (isTimestampTypeSupported()) { // 如果支持Timestamp类型
      assertThat(result.get().getTimestamp(COL_NAME10))
          .describedAs(description)
          .isEqualTo(expected.get(COL_NAME10).getTimestampValue()); // 验证Timestamp列的值
    }
    if (isConditionOnBlobColumnSupported()) { // 如果支持Blob列的条件操作
      assertThat(result.get().getBlob(COL_NAME11))
          .describedAs(description)
          .isEqualTo(expected.get(COL_NAME11).getBlobValue()); // 验证Blob列的值
    }
  }

  @Test
  public void put_withPutIfExistsWhenRecordExists_shouldPutProperly() throws ExecutionException { // 测试当记录存在时使用PutIfExists的Put操作
    random.get().setSeed(seed); // 重置随机数种子

    // Arrange
    putInitialDataWithRandomValues(); // 准备初始数据

    Put put =
        Put.newBuilder(preparePutWithRandomValues())
            .condition(ConditionBuilder.putIfExists())
            .build(); // 构建Put操作，条件为记录存在

    // Act
    storage.put(put); // 执行Put操作

    // Assert
    Optional<Result> result = storage.get(prepareGet()); // 获取操作后的数据
    assertThat(result).isPresent(); // 验证结果存在
    Set<String> columnNames =
        Sets.newHashSet(
            PARTITION_KEY,
            COL_NAME1,
            COL_NAME2,
            COL_NAME3,
            COL_NAME4,
            COL_NAME5,
            COL_NAME6,
            COL_NAME7,
            COL_NAME8,
            COL_NAME9); // 构建预期的列名集合
    if (isTimestampTypeSupported()) { // 如果支持Timestamp类型
      columnNames.add(COL_NAME10); // 添加Timestamp列名
    }
    if (isConditionOnBlobColumnSupported()) { // 如果支持Blob列的条件操作
      columnNames.add(COL_NAME11); // 添加Blob列名
    }
    assertThat(result.get().getContainedColumnNames()).isEqualTo(columnNames); // 验证结果包含的列名与预期一致
    assertThat(result.get().getBoolean(COL_NAME1)).isEqualTo(put.getBooleanValue(COL_NAME1)); // 验证Boolean列的值
    assertThat(result.get().getInt(COL_NAME2)).isEqualTo(put.getIntValue(COL_NAME2)); // 验证Int列的值
    assertThat(result.get().getBigInt(COL_NAME3)).isEqualTo(put.getBigIntValue(COL_NAME3)); // 验证BigInt列的值
    assertThat(result.get().getFloat(COL_NAME4)).isEqualTo(put.getFloatValue(COL_NAME4)); // 验证Float列的值
    assertThat(result.get().getDouble(COL_NAME5)).isEqualTo(put.getDoubleValue(COL_NAME5)); // 验证Double列的值
    assertThat(result.get().getText(COL_NAME6)).isEqualTo(put.getTextValue(COL_NAME6)); // 验证Text列的值
    assertThat(result.get().getDate(COL_NAME7)).isEqualTo(put.getDateValue(COL_NAME7)); // 验证Date列的值
    assertThat(result.get().getTime(COL_NAME8)).isEqualTo(put.getTimeValue(COL_NAME8)); // 验证Time列的值
    assertThat(result.get().getTimestampTZ(COL_NAME9))
        .isEqualTo(put.getTimestampTZValue(COL_NAME9)); // 验证TimestampTZ列的值
    if (isTimestampTypeSupported()) { // 如果支持Timestamp类型
      assertThat(result.get().getTimestamp(COL_NAME10))
          .isEqualTo(put.getTimestampValue(COL_NAME10)); // 验证Timestamp列的值
    }
    if (isConditionOnBlobColumnSupported()) { // 如果支持Blob列的条件操作
      assertThat(result.get().getBlob(COL_NAME11)).isEqualTo(put.getBlobValue(COL_NAME11)); // 验证Blob列的值
    }
  }

  @Test
  public void put_withPutIfExistsWhenRecordDoesNotExist_shouldThrowNoMutationException() // 测试当记录不存在时使用PutIfExists的Put操作应该抛出NoMutationException
      throws ExecutionException {
    random.get().setSeed(seed); // 重置随机数种子

    // Arrange
    Put put =
        Put.newBuilder(preparePutWithRandomValues())
            .condition(ConditionBuilder.putIfExists())
            .build(); // 构建Put操作，条件为记录存在

    // Act Assert
    assertThatThrownBy(() -> storage.put(put)).isInstanceOf(NoMutationException.class); // 验证抛出了NoMutationException异常

    Optional<Result> result = storage.get(prepareGet()); // 获取操作后的数据
    assertThat(result).isNotPresent(); // 验证结果不存在，即记录未被创建
  }

  @Test
  public void put_withPutIfNotExistsWhenRecordDoesNotExist_shouldPutProperly() // 测试当记录不存在时使用PutIfNotExists的Put操作
      throws ExecutionException {
    random.get().setSeed(seed); // 重置随机数种子

    // Arrange
    Put put =
        Put.newBuilder(preparePutWithRandomValues())
            .condition(ConditionBuilder.putIfNotExists())
            .build(); // 构建Put操作，条件为记录不存在

    // Act
    storage.put(put); // 执行Put操作

    // Assert
    Optional<Result> result = storage.get(prepareGet()); // 获取操作后的数据
    assertThat(result).isPresent(); // 验证结果存在
    Set<String> columnNames =
        Sets.newHashSet(
            PARTITION_KEY,
            COL_NAME1,
            COL_NAME2,
            COL_NAME3,
            COL_NAME4,
            COL_NAME5,
            COL_NAME6,
            COL_NAME7,
            COL_NAME8,
            COL_NAME9); // 构建预期的列名集合
    if (isTimestampTypeSupported()) { // 如果支持Timestamp类型
      columnNames.add(COL_NAME10); // 添加Timestamp列名
    }
    if (isConditionOnBlobColumnSupported()) { // 如果支持Blob列的条件操作
      columnNames.add(COL_NAME11); // 添加Blob列名
    }
    assertThat(result.get().getContainedColumnNames()).isEqualTo(columnNames); // 验证结果包含的列名与预期一致
    assertThat(result.get().getBoolean(COL_NAME1)).isEqualTo(put.getBooleanValue(COL_NAME1)); // 验证Boolean列的值
    assertThat(result.get().getInt(COL_NAME2)).isEqualTo(put.getIntValue(COL_NAME2)); // 验证Int列的值
    assertThat(result.get().getBigInt(COL_NAME3)).isEqualTo(put.getBigIntValue(COL_NAME3)); // 验证BigInt列的值
    assertThat(result.get().getFloat(COL_NAME4)).isEqualTo(put.getFloatValue(COL_NAME4)); // 验证Float列的值
    assertThat(result.get().getDouble(COL_NAME5)).isEqualTo(put.getDoubleValue(COL_NAME5)); // 验证Double列的值
    assertThat(result.get().getText(COL_NAME6)).isEqualTo(put.getTextValue(COL_NAME6)); // 验证Text列的值
    assertThat(result.get().getDate(COL_NAME7)).isEqualTo(put.getDateValue(COL_NAME7)); // 验证Date列的值
    assertThat(result.get().getTime(COL_NAME8)).isEqualTo(put.getTimeValue(COL_NAME8)); // 验证Time列的值
    assertThat(result.get().getTimestampTZ(COL_NAME9))
        .isEqualTo(put.getTimestampTZValue(COL_NAME9)); // 验证TimestampTZ列的值
    if (isTimestampTypeSupported()) { // 如果支持Timestamp类型
      assertThat(result.get().getTimestamp(COL_NAME10))
          .isEqualTo(put.getTimestampValue(COL_NAME10)); // 验证Timestamp列的值
    }
    if (isConditionOnBlobColumnSupported()) { // 如果支持Blob列的条件操作
      assertThat(result.get().getBlob(COL_NAME11)).isEqualTo(put.getBlobValue(COL_NAME11)); // 验证Blob列的值
    }
  }

  @Test
  public void put_withPutIfNotExistsWhenRecordExists_shouldThrowNoMutationException() // 测试当记录存在时使用PutIfNotExists的Put操作应该抛出NoMutationException
      throws ExecutionException {
    random.get().setSeed(seed); // 重置随机数种子

    // Arrange
    Map<String, Column<?>> initialData = putInitialDataWithRandomValues(); // 准备初始数据

    Put put =
        Put.newBuilder(preparePutWithRandomValues())
            .condition(ConditionBuilder.putIfNotExists())
            .build(); // 构建Put操作，条件为记录不存在

    // Act Assert
    assertThatThrownBy(() -> storage.put(put)).isInstanceOf(NoMutationException.class); // 验证抛出了NoMutationException异常

    Optional<Result> result = storage.get(prepareGet()); // 获取操作后的数据
    assertThat(result).isPresent(); // 验证结果存在
    Set<String> columnNames =
        Sets.newHashSet(
            PARTITION_KEY,
            COL_NAME1,
            COL_NAME2,
            COL_NAME3,
            COL_NAME4,
            COL_NAME5,
            COL_NAME6,
            COL_NAME7,
            COL_NAME8,
            COL_NAME9); // 构建预期的列名集合
    if (isTimestampTypeSupported()) { // 如果支持Timestamp类型
      columnNames.add(COL_NAME10); // 添加Timestamp列名
    }
    if (isConditionOnBlobColumnSupported()) { // 如果支持Blob列的条件操作
      columnNames.add(COL_NAME11); // 添加Blob列名
    }
    assertThat(result.get().getContainedColumnNames()).isEqualTo(columnNames); // 验证结果包含的列名与预期一致
    assertThat(result.get().getBoolean(COL_NAME1))
        .isEqualTo(initialData.get(COL_NAME1).getBooleanValue()); // 验证Boolean列的值与初始数据一致
    assertThat(result.get().getInt(COL_NAME2)).isEqualTo(initialData.get(COL_NAME2).getIntValue()); // 验证Int列的值与初始数据一致
    assertThat(result.get().getBigInt(COL_NAME3))
        .isEqualTo(initialData.get(COL_NAME3).getBigIntValue()); // 验证BigInt列的值与初始数据一致
    assertThat(result.get().getFloat(COL_NAME4))
        .isEqualTo(initialData.get(COL_NAME4).getFloatValue()); // 验证Float列的值与初始数据一致
    assertThat(result.get().getDouble(COL_NAME5))
        .isEqualTo(initialData.get(COL_NAME5).getDoubleValue()); // 验证Double列的值与初始数据一致
    assertThat(result.get().getText(COL_NAME6))
        .isEqualTo(initialData.get(COL_NAME6).getTextValue()); // 验证Text列的值与初始数据一致
    assertThat(result.get().getDate(COL_NAME7))
        .isEqualTo(initialData.get(COL_NAME7).getDateValue()); // 验证Date列的值与初始数据一致
    assertThat(result.get().getTime(COL_NAME8))
        .isEqualTo(initialData.get(COL_NAME8).getTimeValue()); // 验证Time列的值与初始数据一致
    assertThat(result.get().getTimestampTZ(COL_NAME9))
        .isEqualTo(initialData.get(COL_NAME9).getTimestampTZValue()); // 验证TimestampTZ列的值与初始数据一致
    if (isTimestampTypeSupported()) { // 如果支持Timestamp类型
      assertThat(result.get().getTimestamp(COL_NAME10))
          .isEqualTo(initialData.get(COL_NAME10).getTimestampValue()); // 验证Timestamp列的值与初始数据一致
    }
    if (isConditionOnBlobColumnSupported()) { // 如果支持Blob列的条件操作
      assertThat(result.get().getBlob(COL_NAME11))
          .isEqualTo(initialData.get(COL_NAME11).getBlobValue()); // 验证Blob列的值与初始数据一致
    }
  }

  @Test
  public void delete_withDeleteIfWithSingleCondition_shouldPutProperly() // 测试使用DeleteIf带单个条件的Delete操作是否能正确执行
      throws java.util.concurrent.ExecutionException, InterruptedException {
    executeInParallel( // 并行执行测试
        (operator, dataType) -> { // 对每个操作符和数据类型组合执行测试
          delete_withDeleteIfWithSingleConditionWithSameValue_shouldPutProperly(operator, dataType); // 测试使用相同值的单条件DeleteIf
          delete_withDeleteWithSingleConditionWithRandomValue_shouldPutProperly(operator, dataType); // 测试使用随机值的单条件DeleteIf
          delete_withDeleteIfWithInitialDataWithNullValuesWithSingleCondition_shouldPutProperly( // 测试初始数据为null值的单条件DeleteIf
              operator, dataType);
          delete_withDeleteIfWithInitialDataWithoutValuesWithSingleCondition_shouldPutProperly( // 测试初始数据不包含值的单条件DeleteIf
              operator, dataType);
        });
  }

  private void delete_withDeleteIfWithSingleConditionWithSameValue_shouldPutProperly( // 测试使用相同值的单条件DeleteIf操作
      Operator operator, DataType dataType) throws ExecutionException {
    // Arrange
    Map<String, Column<?>> initialData = putInitialDataWithRandomValues(operator, dataType); // 准备初始数据

    String columnName = getColumnName(dataType); // 获取列名
    Column<?> columnToCompare = initialData.get(columnName); // 获取要比较的列值

    MutationCondition condition =
        ConditionBuilder.deleteIf(buildConditionalExpression(columnToCompare, operator)).build(); // 构建条件表达式
    Delete delete =
        Delete.newBuilder(prepareDelete(operator, dataType)).condition(condition).build(); // 构建Delete操作

    boolean shouldMutate = shouldMutate(initialData.get(columnName), columnToCompare, operator); // 判断是否应该执行变更

    // Act Assert
    delete_withDeleteIf_shouldPutProperly( // 执行并验证DeleteIf操作
        initialData,
        delete,
        shouldMutate,
        prepareGet(operator, dataType),
        description(initialData, delete, columnToCompare, operator));
  }

  private void delete_withDeleteWithSingleConditionWithRandomValue_shouldPutProperly( // 测试使用随机值的单条件DeleteIf操作
      Operator operator, DataType dataType) throws ExecutionException {
    for (int i = 0; i < ATTEMPT_COUNT; i++) { // 执行多次尝试以覆盖更多随机值情况
      // Arrange
      Map<String, Column<?>> initialData = putInitialDataWithRandomValues(operator, dataType); // 准备初始数据

      String columnName = getColumnName(dataType); // 获取列名
      Column<?> columnToCompare = getColumnWithRandomValue(random.get(), columnName, dataType); // 获取随机列值

      MutationCondition condition =
          ConditionBuilder.deleteIf(buildConditionalExpression(columnToCompare, operator)).build(); // 构建条件表达式
      Delete delete =
          Delete.newBuilder(prepareDelete(operator, dataType)).condition(condition).build(); // 构建Delete操作

      boolean shouldMutate = shouldMutate(initialData.get(columnName), columnToCompare, operator); // 判断是否应该执行变更

      // Act Assert
      delete_withDeleteIf_shouldPutProperly( // 执行并验证DeleteIf操作
          initialData,
          delete,
          shouldMutate,
          prepareGet(operator, dataType),
          description(initialData, delete, columnToCompare, operator));
    }
  }

  private void
      delete_withDeleteIfWithInitialDataWithNullValuesWithSingleCondition_shouldPutProperly( // 测试初始数据为null值的单条件DeleteIf操作
          Operator operator, DataType dataType) throws ExecutionException {
    // Arrange
    Map<String, Column<?>> initialData = putInitialDataWithNullValues(operator, dataType); // 准备初始数据，所有列值为null

    String columnName = getColumnName(dataType); // 获取列名
    Column<?> columnToCompare = getColumnWithRandomValue(random.get(), columnName, dataType); // 获取随机列值

    MutationCondition condition =
        ConditionBuilder.deleteIf(buildConditionalExpression(columnToCompare, operator)).build(); // 构建条件表达式
    Delete delete =
        Delete.newBuilder(prepareDelete(operator, dataType)).condition(condition).build(); // 构建Delete操作

    boolean shouldMutate = shouldMutate(initialData.get(columnName), columnToCompare, operator); // 判断是否应该执行变更

    // Act Assert
    delete_withDeleteIf_shouldPutProperly( // 执行并验证DeleteIf操作
        initialData,
        delete,
        shouldMutate,
        prepareGet(operator, dataType),
        description(initialData, delete, columnToCompare, operator));
  }

  private void delete_withDeleteIfWithInitialDataWithoutValuesWithSingleCondition_shouldPutProperly( // 测试初始数据不包含值的单条件DeleteIf操作
      Operator operator, DataType dataType) throws ExecutionException {
    // Arrange
    Map<String, Column<?>> initialData = putInitialDataWithoutValues(operator, dataType); // 准备初始数据，不包含任何列值

    String columnName = getColumnName(dataType); // 获取列名
    Column<?> columnToCompare = getColumnWithRandomValue(random.get(), columnName, dataType); // 获取随机列值

    MutationCondition condition =
        ConditionBuilder.deleteIf(buildConditionalExpression(columnToCompare, operator)).build(); // 构建条件表达式
    Delete delete =
        Delete.newBuilder(prepareDelete(operator, dataType)).condition(condition).build(); // 构建Delete操作

    boolean shouldMutate = shouldMutate(initialData.get(columnName), columnToCompare, operator); // 判断是否应该执行变更

    // Act Assert
    delete_withDeleteIf_shouldPutProperly( // 执行并验证DeleteIf操作
        initialData,
        delete,
        shouldMutate,
        prepareGet(operator, dataType),
        description(initialData, delete, columnToCompare, operator));
  }

  @Test
  public void delete_withDeleteIfWithMultipleConditions_shouldPutProperly() // 测试使用DeleteIf带多个条件的Delete操作是否能正确执行
      throws java.util.concurrent.ExecutionException, InterruptedException {
    executeInParallel( // 并行执行测试
        (firstOperator, firstDataType, secondOperator, secondDataType) -> { // 对每对操作符和数据类型组合执行测试
          delete_withDeleteIfWithMultipleConditionsWithSameValue_shouldPutProperly( // 测试使用相同值的多条件DeleteIf
              firstOperator, firstDataType, secondOperator, secondDataType);
          delete_withDeleteIfWithMultipleConditionsWithRandomValue_shouldPutProperly( // 测试使用随机值的多条件DeleteIf
              firstOperator, firstDataType, secondOperator, secondDataType);
          delete_withDeleteIfWithInitialDataWithNullValuesWithMultipleConditions_shouldPutProperly( // 测试初始数据为null值的多条件DeleteIf
              firstOperator, firstDataType, secondOperator, secondDataType);
          delete_withDeleteIfWithInitialDataWithoutValuesWithMultipleConditions_shouldPutProperly( // 测试初始数据不包含值的多条件DeleteIf
              firstOperator, firstDataType, secondOperator, secondDataType);
        });
  }

  private void delete_withDeleteIfWithMultipleConditionsWithSameValue_shouldPutProperly( // 测试使用相同值的多条件DeleteIf操作
      Operator firstOperator,
      DataType firstDataType,
      Operator secondOperator,
      DataType secondDataType)
      throws ExecutionException {
    // Arrange
    Map<String, Column<?>> initialData =
        putInitialDataWithRandomValues(
            firstOperator, firstDataType, secondOperator, secondDataType); // 准备初始数据

    String firstColumnName = getColumnName(firstDataType); // 获取第一个列名
    Column<?> firstColumnToCompare = initialData.get(firstColumnName); // 获取第一个要比较的列值

    String secondColumnName = getColumnName(secondDataType); // 获取第二个列名
    Column<?> secondColumnToCompare = initialData.get(secondColumnName); // 获取第二个要比较的列值

    MutationCondition condition =
        ConditionBuilder.deleteIf(buildConditionalExpression(firstColumnToCompare, firstOperator))
            .and(buildConditionalExpression(secondColumnToCompare, secondOperator))
            .build(); // 构建多条件表达式，使用AND连接

    boolean shouldMutate =
        shouldMutate(initialData.get(firstColumnName), firstColumnToCompare, firstOperator)
            && shouldMutate(
                initialData.get(secondColumnName), secondColumnToCompare, secondOperator); // 判断是否应该执行变更，两个条件都必须满足

    Delete delete =
        Delete.newBuilder(
                prepareDelete(firstOperator, firstDataType, secondOperator, secondDataType))
            .condition(condition)
            .build(); // 构建Delete操作

    // Act Assert
    delete_withDeleteIf_shouldPutProperly( // 执行并验证DeleteIf操作
        initialData,
        delete,
        shouldMutate,
        prepareGet(firstOperator, firstDataType, secondOperator, secondDataType),
        description(
            initialData,
            delete,
            firstColumnToCompare,
            firstOperator,
            secondColumnToCompare,
            secondOperator));
  }

  private void delete_withDeleteIfWithMultipleConditionsWithRandomValue_shouldPutProperly( // 测试使用随机值的多条件DeleteIf操作
      Operator firstOperator,
      DataType firstDataType,
      Operator secondOperator,
      DataType secondDataType)
      throws ExecutionException {
    for (int i = 0; i < ATTEMPT_COUNT; i++) { // 执行多次尝试以覆盖更多随机值情况
      // Arrange
      Map<String, Column<?>> initialData =
          putInitialDataWithRandomValues(
              firstOperator, firstDataType, secondOperator, secondDataType); // 准备初始数据

      String firstColumnName = getColumnName(firstDataType); // 获取第一个列名
      Column<?> firstColumnToCompare =
          getColumnWithRandomValue(random.get(), firstColumnName, firstDataType); // 获取第一个随机列值

      String secondColumnName = getColumnName(secondDataType); // 获取第二个列名
      Column<?> secondColumnToCompare =
          getColumnWithRandomValue(random.get(), secondColumnName, secondDataType); // 获取第二个随机列值

      MutationCondition condition =
          ConditionBuilder.deleteIf(buildConditionalExpression(firstColumnToCompare, firstOperator))
              .and(buildConditionalExpression(secondColumnToCompare, secondOperator))
              .build(); // 构建多条件表达式，使用AND连接

      boolean shouldMutate =
          shouldMutate(initialData.get(firstColumnName), firstColumnToCompare, firstOperator)
              && shouldMutate(
                  initialData.get(secondColumnName), secondColumnToCompare, secondOperator); // 判断是否应该执行变更，两个条件都必须满足

      Delete delete =
          Delete.newBuilder(
                  prepareDelete(firstOperator, firstDataType, secondOperator, secondDataType))
              .condition(condition)
              .build(); // 构建Delete操作

      // Act Assert
      delete_withDeleteIf_shouldPutProperly( // 执行并验证DeleteIf操作
          initialData,
          delete,
          shouldMutate,
          prepareGet(firstOperator, firstDataType, secondOperator, secondDataType),
          description(
              initialData,
              delete,
              firstColumnToCompare,
              firstOperator,
              secondColumnToCompare,
              secondOperator));
    }
  }

  private void
      delete_withDeleteIfWithInitialDataWithNullValuesWithMultipleConditions_shouldPutProperly( // 测试初始数据为null值的多条件DeleteIf操作
          Operator firstOperator,
          DataType firstDataType,
          Operator secondOperator,
          DataType secondDataType)
          throws ExecutionException {
    // Arrange
    Map<String, Column<?>> initialData =
        putInitialDataWithNullValues(firstOperator, firstDataType, secondOperator, secondDataType); // 准备初始数据，所有列值为null

    String firstColumnName = getColumnName(firstDataType); // 获取第一个列名
    Column<?> firstColumnToCompare =
        getColumnWithRandomValue(random.get(), firstColumnName, firstDataType); // 获取第一个随机列值

    String secondColumnName = getColumnName(secondDataType); // 获取第二个列名
    Column<?> secondColumnToCompare =
        getColumnWithRandomValue(random.get(), secondColumnName, secondDataType); // 获取第二个随机列值

    MutationCondition condition =
        ConditionBuilder.deleteIf(buildConditionalExpression(firstColumnToCompare, firstOperator))
            .and(buildConditionalExpression(secondColumnToCompare, secondOperator))
            .build(); // 构建多条件表达式，使用AND连接

    boolean shouldMutate =
        shouldMutate(initialData.get(firstColumnName), firstColumnToCompare, firstOperator)
            && shouldMutate(
                initialData.get(secondColumnName), secondColumnToCompare, secondOperator); // 判断是否应该执行变更，两个条件都必须满足

    Delete delete =
        Delete.newBuilder(
                prepareDelete(firstOperator, firstDataType, secondOperator, secondDataType))
            .condition(condition)
            .build(); // 构建Delete操作

    // Act Assert
    delete_withDeleteIf_shouldPutProperly( // 执行并验证DeleteIf操作
        initialData,
        delete,
        shouldMutate,
        prepareGet(firstOperator, firstDataType, secondOperator, secondDataType),
        description(
            initialData,
            delete,
            firstColumnToCompare,
            firstOperator,
            secondColumnToCompare,
            secondOperator));
  }

  private void
      delete_withDeleteIfWithInitialDataWithoutValuesWithMultipleConditions_shouldPutProperly( // 测试初始数据不包含值的多条件DeleteIf操作
          Operator firstOperator,
          DataType firstDataType,
          Operator secondOperator,
          DataType secondDataType)
          throws ExecutionException {
    // Arrange
    Map<String, Column<?>> initialData =
        putInitialDataWithoutValues(firstOperator, firstDataType, secondOperator, secondDataType); // 准备初始数据，不包含任何列值

    String firstColumnName = getColumnName(firstDataType); // 获取第一个列名
    Column<?> firstColumnToCompare =
        getColumnWithRandomValue(random.get(), firstColumnName, firstDataType); // 获取第一个随机列值

    String secondColumnName = getColumnName(secondDataType); // 获取第二个列名
    Column<?> secondColumnToCompare =
        getColumnWithRandomValue(random.get(), secondColumnName, secondDataType); // 获取第二个随机列值

    MutationCondition condition =
        ConditionBuilder.deleteIf(buildConditionalExpression(firstColumnToCompare, firstOperator))
            .and(buildConditionalExpression(secondColumnToCompare, secondOperator))
            .build(); // 构建多条件表达式，使用AND连接

    boolean shouldMutate =
        shouldMutate(initialData.get(firstColumnName), firstColumnToCompare, firstOperator)
            && shouldMutate(
                initialData.get(secondColumnName), secondColumnToCompare, secondOperator); // 判断是否应该执行变更，两个条件都必须满足

    Delete delete =
        Delete.newBuilder(
                prepareDelete(firstOperator, firstDataType, secondOperator, secondDataType))
            .condition(condition)
            .build(); // 构建Delete操作

    // Act Assert
    delete_withDeleteIf_shouldPutProperly( // 执行并验证DeleteIf操作
        initialData,
        delete,
        shouldMutate,
        prepareGet(firstOperator, firstDataType, secondOperator, secondDataType),
        description(
            initialData,
            delete,
            firstColumnToCompare,
            firstOperator,
            secondColumnToCompare,
            secondOperator));
  }

  private void delete_withDeleteIf_shouldPutProperly( // 执行并验证DeleteIf操作的核心方法
      Map<String, Column<?>> initialData,
      Delete delete,
      boolean shouldMutate,
      Get get,
      String description)
      throws ExecutionException {
    Throwable thrown = catchThrowable(() -> storage.delete(delete)); // 执行Delete操作并捕获可能的异常
    if (shouldMutate) { // 如果应该执行变更
      assertThat(thrown).describedAs(description).isNull(); // 验证没有抛出异常

      Optional<Result> result = storage.get(get); // 获取操作后的数据
      assertThat(result).describedAs(description).isNotPresent(); // 验证结果不存在，即记录已被删除
    } else { // 如果不应该执行变更
      assertThat(thrown).describedAs(description).isInstanceOf(NoMutationException.class); // 验证抛出了NoMutationException异常

      Optional<Result> result = storage.get(get); // 获取操作后的数据
      assertThat(result).describedAs(description).isPresent(); // 验证结果存在，即记录未被删除
      Set<String> columnNames =
          Sets.newHashSet(
              PARTITION_KEY,
              COL_NAME1,
              COL_NAME2,
              COL_NAME3,
              COL_NAME4,
              COL_NAME5,
              COL_NAME6,
              COL_NAME7,
              COL_NAME8,
              COL_NAME9); // 构建预期的列名集合
      if (isTimestampTypeSupported()) { // 如果支持Timestamp类型
        columnNames.add(COL_NAME10); // 添加Timestamp列名
      }
      if (isConditionOnBlobColumnSupported()) { // 如果支持Blob列的条件操作
        columnNames.add(COL_NAME11); // 添加Blob列名
      }
      assertThat(result.get().getContainedColumnNames())
          .describedAs(description)
          .isEqualTo(columnNames); // 验证结果包含的列名与预期一致

      assertThat(result.get().isNull(COL_NAME1))
          .describedAs(description)
          .isEqualTo(initialData.get(COL_NAME1).hasNullValue()); // 验证Boolean列的null状态与初始数据一致
      assertThat(result.get().getBoolean(COL_NAME1))
          .describedAs(description)
          .isEqualTo(initialData.get(COL_NAME1).getBooleanValue()); // 验证Boolean列的值与初始数据一致
      assertThat(result.get().isNull(COL_NAME2))
          .describedAs(description)
          .isEqualTo(initialData.get(COL_NAME2).hasNullValue()); // 验证Int列的null状态与初始数据一致
      assertThat(result.get().getInt(COL_NAME2))
          .describedAs(description)
          .isEqualTo(initialData.get(COL_NAME2).getIntValue()); // 验证Int列的值与初始数据一致
      assertThat(result.get().isNull(COL_NAME3))
          .describedAs(description)
          .isEqualTo(initialData.get(COL_NAME3).hasNullValue()); // 验证BigInt列的null状态与初始数据一致
      assertThat(result.get().getBigInt(COL_NAME3))
          .describedAs(description)
          .isEqualTo(initialData.get(COL_NAME3).getBigIntValue()); // 验证BigInt列的值与初始数据一致
      assertThat(result.get().isNull(COL_NAME4))
          .describedAs(description)
          .isEqualTo(initialData.get(COL_NAME4).hasNullValue()); // 验证Float列的null状态与初始数据一致
      assertThat(result.get().getFloat(COL_NAME4))
          .describedAs(description)
          .isEqualTo(initialData.get(COL_NAME4).getFloatValue()); // 验证Float列的值与初始数据一致
      assertThat(result.get().isNull(COL_NAME5))
          .describedAs(description)
          .isEqualTo(initialData.get(COL_NAME5).hasNullValue()); // 验证Double列的null状态与初始数据一致
      assertThat(result.get().getDouble(COL_NAME5))
          .describedAs(description)
          .isEqualTo(initialData.get(COL_NAME5).getDoubleValue()); // 验证Double列的值与初始数据一致
      assertThat(result.get().getText(COL_NAME6))
          .describedAs(description)
          .isEqualTo(initialData.get(COL_NAME6).getTextValue()); // 验证Text列的值与初始数据一致
      assertThat(result.get().getDate(COL_NAME7))
          .describedAs(description)
          .isEqualTo(initialData.get(COL_NAME7).getDateValue()); // 验证Date列的值与初始数据一致
      assertThat(result.get().getTime(COL_NAME8))
          .describedAs(description)
          .isEqualTo(initialData.get(COL_NAME8).getTimeValue()); // 验证Time列的值与初始数据一致
      assertThat(result.get().getTimestampTZ(COL_NAME9))
          .describedAs(description)
          .isEqualTo(initialData.get(COL_NAME9).getTimestampTZValue()); // 验证TimestampTZ列的值与初始数据一致
      if (isTimestampTypeSupported()) { // 如果支持Timestamp类型
        assertThat(result.get().getTimestamp(COL_NAME10))
            .describedAs(description)
            .isEqualTo(initialData.get(COL_NAME10).getTimestampValue()); // 验证Timestamp列的值与初始数据一致
      }
      if (isConditionOnBlobColumnSupported()) { // 如果支持Blob列的条件操作
        assertThat(result.get().getBlob(COL_NAME11))
            .describedAs(description)
            .isEqualTo(initialData.get(COL_NAME11).getBlobValue()); // 验证Blob列的值与初始数据一致
      }
    }
  }

  @Test
  public void delete_withDeleteIfExistsWhenRecordExists_shouldPutProperly() // 测试当记录存在时使用DeleteIfExists的Delete操作
      throws ExecutionException {
    random.get().setSeed(seed); // 重置随机数种子

    // Arrange
    putInitialDataWithRandomValues(); // 准备初始数据

    Delete delete =
        Delete.newBuilder(prepareDelete()).condition(ConditionBuilder.deleteIfExists()).build(); // 构建Delete操作，条件为记录存在

    // Act
    storage.delete(delete); // 执行Delete操作

    // Assert
    Optional<Result> result = storage.get(prepareGet()); // 获取操作后的数据
    assertThat(result).isNotPresent(); // 验证结果不存在，即记录已被删除
  }

  @Test
  public void delete_withDeleteIfExistsWhenRecordDoesNotExist_shouldThrowNoMutationException() // 测试当记录不存在时使用DeleteIfExists的Delete操作应该抛出NoMutationException
      throws ExecutionException {
    random.get().setSeed(seed); // 重置随机数种子

    // Arrange
    Delete delete =
        Delete.newBuilder(prepareDelete()).condition(ConditionBuilder.deleteIfExists()).build(); // 构建Delete操作，条件为记录存在

    // Act Assert
    assertThatThrownBy(() -> storage.delete(delete)).isInstanceOf(NoMutationException.class); // 验证抛出了NoMutationException异常

    Optional<Result> result = storage.get(prepareGet()); // 获取操作后的数据
    assertThat(result).isNotPresent(); // 验证结果不存在，即记录未被创建
  }

  private Get prepareGet() { // 准备Get操作，使用默认的操作符和数据类型
    return prepareGet(Operator.EQ, DataType.INT);
  }

  private Get prepareGet(Operator operator, DataType dataType) { // 准备Get操作，使用指定的操作符和数据类型
    return prepareGet(operator, dataType, null, null);
  }

  private Get prepareGet( // 准备Get操作，支持两个操作符和数据类型
      Operator firstOperator,
      DataType firstDataType,
      @Nullable Operator secondOperator,
      @Nullable DataType secondDataType) {
    return Get.newBuilder()
        .namespace(namespace) // 设置命名空间
        .table(TABLE) // 设置表名
        .partitionKey(
            Key.ofText(
                PARTITION_KEY,
                getPartitionKeyValue(firstOperator, firstDataType, secondOperator, secondDataType))) // 设置分区键
        .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
        .build(); // 构建Get操作
  }

  private Put preparePutWithRandomValues() { // 准备Put操作，使用默认的操作符和数据类型
    return preparePutWithRandomValues(Operator.EQ, DataType.INT);
  }

  private Put preparePutWithRandomValues(Operator operator, DataType dataType) { // 准备Put操作，使用指定的操作符和数据类型
    return preparePutWithRandomValues(operator, dataType, null, null);
  }

  private Put preparePutWithRandomValues( // 准备Put操作，支持两个操作符和数据类型
      Operator firstOperator,
      DataType firstDataType,
      @Nullable Operator secondOperator,
      @Nullable DataType secondDataType) {
    PutBuilder.Buildable put =
        Put.newBuilder()
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(
                Key.ofText(
                    PARTITION_KEY,
                    getPartitionKeyValue(
                        firstOperator, firstDataType, secondOperator, secondDataType))) // 设置分区键
            .value(getColumnWithRandomValue(random.get(), COL_NAME1, DataType.BOOLEAN)) // 添加Boolean列值
            .value(getColumnWithRandomValue(random.get(), COL_NAME2, DataType.INT)) // 添加Int列值
            .value(getColumnWithRandomValue(random.get(), COL_NAME3, DataType.BIGINT)) // 添加BigInt列值
            .value(getColumnWithRandomValue(random.get(), COL_NAME4, DataType.FLOAT)) // 添加Float列值
            .value(getColumnWithRandomValue(random.get(), COL_NAME5, DataType.DOUBLE)) // 添加Double列值
            .value(getColumnWithRandomValue(random.get(), COL_NAME6, DataType.TEXT)) // 添加Text列值
            .value(getColumnWithRandomValue(random.get(), COL_NAME7, DataType.DATE)) // 添加Date列值
            .value(getColumnWithRandomValue(random.get(), COL_NAME8, DataType.TIME)) // 添加Time列值
            .value(getColumnWithRandomValue(random.get(), COL_NAME9, DataType.TIMESTAMPTZ)) // 添加TimestampTZ列值
            .consistency(Consistency.LINEARIZABLE); // 设置一致性级别为线性一致性
    if (isTimestampTypeSupported()) { // 如果支持Timestamp类型
      put.value(getColumnWithRandomValue(random.get(), COL_NAME10, DataType.TIMESTAMP)); // 添加Timestamp列值
    }
    if (isConditionOnBlobColumnSupported()) { // 如果支持Blob列的条件操作
      put.value(getColumnWithRandomValue(random.get(), COL_NAME11, DataType.BLOB)); // 添加Blob列值
    }
    return put.build(); // 构建Put操作
  }

  private Delete prepareDelete() { // 准备Delete操作，使用默认的操作符和数据类型
    return prepareDelete(Operator.EQ, DataType.INT);
  }

  private Delete prepareDelete(Operator operator, DataType dataType) { // 准备Delete操作，使用指定的操作符和数据类型
    return prepareDelete(operator, dataType, null, null);
  }

  private Delete prepareDelete( // 准备Delete操作，支持两个操作符和数据类型
      Operator firstOperator,
      DataType firstDataType,
      @Nullable Operator secondOperator,
      @Nullable DataType secondDataType) {
    return Delete.newBuilder()
        .namespace(namespace) // 设置命名空间
        .table(TABLE) // 设置表名
        .partitionKey(
            Key.ofText(
                PARTITION_KEY,
                getPartitionKeyValue(firstOperator, firstDataType, secondOperator, secondDataType))) // 设置分区键
        .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
        .build(); // 构建Delete操作
  }

  private Map<String, Column<?>> putInitialDataWithRandomValues() throws ExecutionException { // 准备初始数据，使用默认的操作符和数据类型
    return putInitialDataWithRandomValues(Operator.EQ, DataType.INT);
  }

  private Map<String, Column<?>> putInitialDataWithRandomValues( // 准备初始数据，使用指定的操作符和数据类型
      Operator operator, DataType dataType) throws ExecutionException {
    return putInitialDataWithRandomValues(operator, dataType, null, null);
  }

  private Map<String, Column<?>> putInitialDataWithRandomValues( // 准备初始数据，支持两个操作符和数据类型
      Operator firstOperator,
      DataType firstDataType,
      @Nullable Operator secondOperator,
      @Nullable DataType secondDataType)
      throws ExecutionException {
    try {
      storage.delete( // 尝试删除可能存在的记录
          Delete.newBuilder(
                  prepareDelete(firstOperator, firstDataType, secondOperator, secondDataType))
              .condition(ConditionBuilder.deleteIfExists())
              .build());
    } catch (NoMutationException ignored) { // 如果记录不存在，忽略异常
      // ignored
    }

    Put initialPut =
        Put.newBuilder(
                preparePutWithRandomValues(
                    firstOperator, firstDataType, secondOperator, secondDataType))
            .condition(ConditionBuilder.putIfNotExists())
            .build(); // 构建Put操作，条件为记录不存在
    storage.put(initialPut); // 执行Put操作
    return initialPut.getColumns(); // 返回插入的列数据
  }

  private Map<String, Column<?>> putInitialDataWithNullValues(Operator operator, DataType dataType) // 准备初始数据，所有列值为null
      throws ExecutionException {
    return putInitialDataWithNullValues(operator, dataType, null, null);
  }

  private Map<String, Column<?>> putInitialDataWithNullValues( // 准备初始数据，所有列值为null，支持两个操作符和数据类型
      Operator firstOperator,
      DataType firstDataType,
      @Nullable Operator secondOperator,
      @Nullable DataType secondDataType)
      throws ExecutionException {
    try {
      storage.delete( // 尝试删除可能存在的记录
          Delete.newBuilder(
                  prepareDelete(firstOperator, firstDataType, secondOperator, secondDataType))
              .condition(ConditionBuilder.deleteIfExists())
              .build());
    } catch (NoMutationException ignored) { // 如果记录不存在，忽略异常
      // ignored
    }

    Put initialPut =
        Put.newBuilder(
                preparePutWithNullValues(
                    firstOperator, firstDataType, secondOperator, secondDataType))
            .condition(ConditionBuilder.putIfNotExists())
            .build(); // 构建Put操作，条件为记录不存在
    storage.put(initialPut); // 执行Put操作
    return initialPut.getColumns(); // 返回插入的列数据
  }

  private Put preparePutWithNullValues( // 准备Put操作，所有列值为null
      Operator firstOperator,
      DataType firstDataType,
      @Nullable Operator secondOperator,
      @Nullable DataType secondDataType) {
    PutBuilder.Buildable put =
        Put.newBuilder()
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(
                Key.ofText(
                    PARTITION_KEY,
                    getPartitionKeyValue(
                        firstOperator, firstDataType, secondOperator, secondDataType))) // 设置分区键
            .booleanValue(COL_NAME1, null) // 设置Boolean列值为null
            .intValue(COL_NAME2, null) // 设置Int列值为null
            .bigIntValue(COL_NAME3, null) // 设置BigInt列值为null
            .floatValue(COL_NAME4, null) // 设置Float列值为null
            .doubleValue(COL_NAME5, null) // 设置Double列值为null
            .textValue(COL_NAME6, null) // 设置Text列值为null
            .dateValue(COL_NAME7, null) // 设置Date列值为null
            .timeValue(COL_NAME8, null) // 设置Time列值为null
            .timestampTZValue(COL_NAME9, null) // 设置TimestampTZ列值为null
            .consistency(Consistency.LINEARIZABLE); // 设置一致性级别为线性一致性

    if (isTimestampTypeSupported()) { // 如果支持Timestamp类型
      put.timestampValue(COL_NAME10, null); // 设置Timestamp列值为null
    }
    if (isConditionOnBlobColumnSupported()) { // 如果支持Blob列的条件操作
      put.blobValue(COL_NAME11, (ByteBuffer) null); // 设置Blob列值为null
    }

    return put.build(); // 构建Put操作
  }

  private Map<String, Column<?>> putInitialDataWithoutValues(Operator operator, DataType dataType) // 准备初始数据，不包含任何列值
      throws ExecutionException {
    return putInitialDataWithoutValues(operator, dataType, null, null);
  }

  private Map<String, Column<?>> putInitialDataWithoutValues( // 准备初始数据，不包含任何列值，支持两个操作符和数据类型
      Operator firstOperator,
      DataType firstDataType,
      @Nullable Operator secondOperator,
      @Nullable DataType secondDataType)
      throws ExecutionException {
    try {
      storage.delete( // 尝试删除可能存在的记录
          Delete.newBuilder(
                  prepareDelete(firstOperator, firstDataType, secondOperator, secondDataType))
              .condition(ConditionBuilder.deleteIfExists())
              .build());
    } catch (NoMutationException ignored) { // 如果记录不存在，忽略异常
      // ignored
    }

    Put initialPut =
        Put.newBuilder(
                preparePutWithoutValues(
                    firstOperator, firstDataType, secondOperator, secondDataType))
            .condition(ConditionBuilder.putIfNotExists())
            .build(); // 构建Put操作，条件为记录不存在
    storage.put(initialPut); // 执行Put操作
    ImmutableMap.Builder<String, Column<?>> columns =
        ImmutableMap.<String, Column<?>>builder()
            .put(
                PARTITION_KEY,
                TextColumn.of(
                    PARTITION_KEY,
                    getPartitionKeyValue(
                        firstOperator, firstDataType, secondOperator, secondDataType))) // 添加分区键
            .put(COL_NAME1, BooleanColumn.ofNull(COL_NAME1)) // 添加Boolean列，值为null
            .put(COL_NAME2, IntColumn.ofNull(COL_NAME2)) // 添加Int列，值为null
            .put(COL_NAME3, BigIntColumn.ofNull(COL_NAME3)) // 添加BigInt列，值为null
            .put(COL_NAME4, FloatColumn.ofNull(COL_NAME4)) // 添加Float列，值为null
            .put(COL_NAME5, DoubleColumn.ofNull(COL_NAME5)) // 添加Double列，值为null
            .put(COL_NAME6, TextColumn.ofNull(COL_NAME6)) // 添加Text列，值为null
            .put(COL_NAME7, DateColumn.ofNull(COL_NAME7)) // 添加Date列，值为null
            .put(COL_NAME8, TimeColumn.ofNull(COL_NAME8)) // 添加Time列，值为null
            .put(COL_NAME9, TimestampTZColumn.ofNull(COL_NAME9)); // 添加TimestampTZ列，值为null
    if (isTimestampTypeSupported()) { // 如果支持Timestamp类型
      columns.put(COL_NAME10, TimestampColumn.ofNull(COL_NAME10)); // 添加Timestamp列，值为null
    }
    if (isConditionOnBlobColumnSupported()) { // 如果支持Blob列的条件操作
      columns.put(COL_NAME11, BlobColumn.ofNull(COL_NAME11)); // 添加Blob列，值为null
    }

    return columns.build(); // 返回列数据映射
  }

  private Put preparePutWithoutValues( // 准备Put操作，不包含任何列值
      Operator firstOperator,
      DataType firstDataType,
      @Nullable Operator secondOperator,
      @Nullable DataType secondDataType) {
    return Put.newBuilder()
        .namespace(namespace) // 设置命名空间
        .table(TABLE) // 设置表名
        .partitionKey(
            Key.ofText(
                PARTITION_KEY,
                getPartitionKeyValue(firstOperator, firstDataType, secondOperator, secondDataType))) // 设置分区键
        .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
        .build(); // 构建Put操作
  }

  private String getPartitionKeyValue( // 根据操作符和数据类型生成分区键值
      Operator firstOperator,
      DataType firstDataType,
      @Nullable Operator secondOperator,
      @Nullable DataType secondDataType) {
    return firstOperator.name()
        + "-"
        + firstDataType.name()
        + (secondOperator == null ? "" : "-" + secondOperator.name())
        + (secondDataType == null ? "" : "-" + secondDataType.name()); // 组合操作符和数据类型名称作为分区键值
  }

  private String getColumnName(DataType dataType) { // 根据数据类型获取对应的列名
    switch (dataType) {
      case BOOLEAN:
        return COL_NAME1;
      case INT:
        return COL_NAME2;
      case BIGINT:
        return COL_NAME3;
      case FLOAT:
        return COL_NAME4;
      case DOUBLE:
        return COL_NAME5;
      case TEXT:
        return COL_NAME6;
      case DATE:
        return COL_NAME7;
      case TIME:
        return COL_NAME8;
      case TIMESTAMPTZ:
        return COL_NAME9;
      case TIMESTAMP:
        return COL_NAME10;
      case BLOB:
        return COL_NAME11;
      default:
        throw new AssertionError(); // 如果遇到未知的数据类型，抛出断言错误
    }
  }

  private ConditionalExpression buildConditionalExpression( // 构建条件表达式
      Column<?> columnToCompare, Operator operator) {
    if (operator == Operator.IS_NULL || operator == Operator.IS_NOT_NULL) { // 如果操作符是IS_NULL或IS_NOT_NULL
      switch (columnToCompare.getDataType()) { // 根据列的数据类型创建null列
        case BOOLEAN:
          return ConditionBuilder.buildConditionalExpression(
              BooleanColumn.ofNull(columnToCompare.getName()), operator);
        case INT:
          return ConditionBuilder.buildConditionalExpression(
              IntColumn.ofNull(columnToCompare.getName()), operator);
        case BIGINT:
          return ConditionBuilder.buildConditionalExpression(
              BigIntColumn.ofNull(columnToCompare.getName()), operator);
        case FLOAT:
          return ConditionBuilder.buildConditionalExpression(
              FloatColumn.ofNull(columnToCompare.getName()), operator);
        case DOUBLE:
          return ConditionBuilder.buildConditionalExpression(
              DoubleColumn.ofNull(columnToCompare.getName()), operator);
        case TEXT:
          return ConditionBuilder.buildConditionalExpression(
              TextColumn.ofNull(columnToCompare.getName()), operator);
        case BLOB:
          return ConditionBuilder.buildConditionalExpression(
              BlobColumn.ofNull(columnToCompare.getName()), operator);
        case DATE:
          return ConditionBuilder.buildConditionalExpression(
              DateColumn.ofNull(columnToCompare.getName()), operator);
        case TIME:
          return ConditionBuilder.buildConditionalExpression(
              TimeColumn.ofNull(columnToCompare.getName()), operator);
        case TIMESTAMPTZ:
          return ConditionBuilder.buildConditionalExpression(
              TimestampTZColumn.ofNull(columnToCompare.getName()), operator);
        case TIMESTAMP:
          return ConditionBuilder.buildConditionalExpression(
              TimestampColumn.ofNull(columnToCompare.getName()), operator);
        default:
          throw new AssertionError(); // 如果遇到未知的数据类型，抛出断言错误
      }
    }
    return ConditionBuilder.buildConditionalExpression(columnToCompare, operator); // 使用列值和操作符构建条件表达式
  }

  protected boolean shouldMutate( // 判断是否应该执行变更
      Column<?> initialColumn, Column<?> columnToCompare, Operator operator) {
    switch (operator) { // 根据操作符判断条件是否满足
      case EQ:
        return !initialColumn.hasNullValue()
            && Ordering.natural().compare(initialColumn, columnToCompare) == 0; // 判断是否相等
      case NE:
        return !initialColumn.hasNullValue()
            && Ordering.natural().compare(initialColumn, columnToCompare) != 0; // 判断是否不相等
      case GT:
        return !initialColumn.hasNullValue()
            && Ordering.natural().compare(initialColumn, columnToCompare) > 0; // 判断是否大于
      case GTE:
        return !initialColumn.hasNullValue()
            && Ordering.natural().compare(initialColumn, columnToCompare) >= 0; // 判断是否大于等于
      case LT:
        return !initialColumn.hasNullValue()
            && Ordering.natural().compare(initialColumn, columnToCompare) < 0; // 判断是否小于
      case LTE:
        return !initialColumn.hasNullValue()
            && Ordering.natural().compare(initialColumn, columnToCompare) <= 0; // 判断是否小于等于
      case IS_NULL:
        return initialColumn.hasNullValue(); // 判断是否为null
      case IS_NOT_NULL:
        return !initialColumn.hasNullValue(); // 判断是否不为null
      default:
        throw new AssertionError(); // 如果遇到未知的操作符，抛出断言错误
    }
  }

  protected Column<?> getColumnWithRandomValue( // 获取具有随机值的列
      Random random, String columnName, DataType dataType) {
    return TestUtils.getColumnWithRandomValue(random, columnName, dataType, true); // 使用TestUtils工具类生成随机列值
  }

  private String description( // 生成测试描述信息
      Map<String, Column<?>> initialData,
      Mutation mutation,
      Column<?> columnToCompare,
      Operator operator) {
    return String.format(
        "initialData: %s, mutation: %s, columnToCompare: %s, operator: %s",
        initialData, mutation, columnToCompare, operator); // 格式化输出测试参数
  }

  private String description( // 生成测试描述信息，支持两个条件
      Map<String, Column<?>> initialData,
      Mutation mutation,
      Column<?> firstColumnToCompare,
      Operator firstOperator,
      Column<?> secondColumnToCompare,
      Operator secondOperator) {
    return String.format(
        "initialData: %s, mutation: %s, firstColumnToCompare: %s, firstOperator: %s, "
            + "secondColumnToCompare: %s, secondOperator: %s",
        initialData,
        mutation,
        firstColumnToCompare,
        firstOperator,
        secondColumnToCompare,
        secondOperator); // 格式化输出测试参数
  }

  private void executeInParallel(TestForSingleCondition test) // 并行执行单条件测试
      throws java.util.concurrent.ExecutionException, InterruptedException {
    List<Callable<Void>> testCallables = new ArrayList<>(); // 创建测试任务列表
    for (OperatorAndDataType operatorAndDataType : operatorAndDataTypeList) { // 遍历所有操作符和数据类型组合
      testCallables.add(
          () -> {
            random.get().setSeed(seed); // 重置随机数种子

            test.execute(operatorAndDataType.getOperator(), operatorAndDataType.getDataType()); // 执行测试
            return null; // 返回null
          });
    }
    executeInParallel(testCallables); // 并行执行所有测试任务
  }

  private void executeInParallel(TestForMultipleConditions test) // 并行执行多条件测试
      throws java.util.concurrent.ExecutionException, InterruptedException {
    List<Callable<Void>> testCallables = new ArrayList<>(); // 创建测试任务列表
    for (OperatorAndDataType firstOperatorAndDataType : operatorAndDataTypeList) { // 遍历所有第一个操作符和数据类型组合
      for (OperatorAndDataType secondOperatorAndDataType : operatorAndDataTypeList) { // 遍历所有第二个操作符和数据类型组合
        testCallables.add(
            () -> {
              random.get().setSeed(seed); // 重置随机数种子

              test.execute(
                  firstOperatorAndDataType.getOperator(),
                  firstOperatorAndDataType.getDataType(),
                  secondOperatorAndDataType.getOperator(),
                  secondOperatorAndDataType.getDataType()); // 执行测试
              return null; // 返回null
            });
      }
    }
    executeInParallel(testCallables); // 并行执行所有测试任务
  }

  private void executeInParallel(List<Callable<Void>> testCallables) // 并行执行测试任务
      throws InterruptedException, java.util.concurrent.ExecutionException {
    List<Future<Void>> futures = executorService.invokeAll(testCallables); // 提交所有测试任务到线程池
    for (Future<Void> future : futures) { // 等待所有测试任务完成
      future.get();
    }
  }

  @FunctionalInterface
  private interface TestForSingleCondition { // 单条件测试函数式接口
    void execute(Operator operator, DataType dataType) throws Exception; // 执行单条件测试
  }

  @FunctionalInterface
  private interface TestForMultipleConditions { // 多条件测试函数式接口
    void execute(
        Operator firstOperator,
        DataType firstDataType,
        Operator secondOperator,
        DataType secondDataType)
        throws Exception; // 执行多条件测试
  }

  public static class OperatorAndDataType { // 操作符和数据类型组合类
    private final Operator operator; // 操作符
    private final DataType dataType; // 数据类型

    public OperatorAndDataType(Operator operator, DataType dataType) { // 构造函数
      this.operator = operator;
      this.dataType = dataType;
    }

    public Operator getOperator() { // 获取操作符
      return operator;
    }

    public DataType getDataType() { // 获取数据类型
      return dataType;
    }
  }

  protected boolean isTimestampTypeSupported() { // 判断是否支持Timestamp类型
    return true;
  }

  protected boolean isConditionOnBlobColumnSupported() { // 判断是否支持Blob列的条件操作
    return true;
  }
}