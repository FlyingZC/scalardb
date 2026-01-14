package com.scalar.db.dataloader.core.dataimport.dao; // 声明测试类所在的包路径，该包包含数据导入相关的DAO（数据访问对象）测试

import static com.scalar.db.dataloader.core.UnitTestUtils.TEST_COLUMN_1_PK; // 静态导入测试工具类中的测试列常量：第一个分区键列名
import static com.scalar.db.dataloader.core.UnitTestUtils.TEST_COLUMN_2_CK; // 静态导入测试工具类中的测试列常量：第二个聚类键列名
import static com.scalar.db.dataloader.core.UnitTestUtils.TEST_COLUMN_4; // 静态导入测试工具类中的测试列常量：第四个普通列名
import static com.scalar.db.dataloader.core.UnitTestUtils.TEST_COLUMN_5; // 静态导入测试工具类中的测试列常量：第五个普通列名
import static com.scalar.db.dataloader.core.UnitTestUtils.TEST_COLUMN_6; // 静态导入测试工具类中的测试列常量：第六个普通列名
import static com.scalar.db.dataloader.core.UnitTestUtils.TEST_NAMESPACE; // 静态导入测试工具类中的测试命名空间常量
import static com.scalar.db.dataloader.core.UnitTestUtils.TEST_TABLE_NAME; // 静态导入测试工具类中的测试表名常量
import static com.scalar.db.dataloader.core.UnitTestUtils.TEST_VALUE_INT; // 静态导入测试工具类中的测试整数值常量
import static com.scalar.db.dataloader.core.UnitTestUtils.TEST_VALUE_LONG; // 静态导入测试工具类中的测试长整数值常量
import static org.assertj.core.api.Assertions.assertThat; // 静态导入AssertJ断言库的核心断言方法，用于测试验证

import com.scalar.db.api.Scan; // 导入ScalarDB核心API中的Scan类，用于执行扫描操作
import com.scalar.db.api.ScanBuilder; // 导入ScalarDB核心API中的ScanBuilder类，用于构建扫描对象
import com.scalar.db.dataloader.core.ScanRange; // 导入DataLoader核心模块的ScanRange类，封装扫描范围信息
import com.scalar.db.io.Key; // 导入ScalarDB IO模块的Key类，用于表示数据库键（包含分区键和聚类键）
import java.util.ArrayList; // 导入Java集合框架的ArrayList类，用于动态数组列表
import java.util.Arrays; // 导入Java工具类的Arrays类，用于数组操作
import java.util.List; // 导入Java集合框架的List接口，表示有序集合
import org.junit.jupiter.api.BeforeEach; // 导入JUnit 5的BeforeEach注解，标记在每个测试方法执行前运行的初始化方法
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，标记测试方法

class ScalarDbDaoTest { // ScalarDbDao测试类，用于验证ScalarDbDao类的createScan方法在各种场景下的正确性，确保扫描对象构建符合预期

  private static final int TEST_VALUE_INT_MIN = 1; // 私有静态常量：测试用整数值的最小值，用于设置扫描范围的起始边界
  private ScalarDbDao dao; // 成员变量：ScalarDbDao实例，用于测试数据访问对象的各种扫描创建方法

  @BeforeEach // JUnit 5注解：标记该方法在每个测试方法执行前运行，用于初始化测试环境
  void setUp() { // 测试前置设置方法，在每个测试方法执行前初始化必要的测试对象
    this.dao = new ScalarDbDao(); // 创建ScalarDbDao的新实例，确保每个测试使用独立的DAO对象，避免测试间的状态污染
  }

  @Test // JUnit 5注解：标记该方法为测试方法，验证createScan方法在带有分区键的场景下是否能正确创建Scan对象
  void createScan_scanWithPartitionKey_shouldCreateScanObjectWithPartitionKey() { // 测试方法：验证createScan方法在提供分区键时能正确创建包含分区键的Scan对象

    // Create Scan Object // 注释：创建Scan对象，用于测试DAO的createScan方法
    Scan scan = // 声明Scan类型的变量scan，用于接收DAO创建的扫描对象
        this.dao.createScan( // 调用dao对象的createScan方法，创建扫描对象
            TEST_NAMESPACE, // 参数1：命名空间，指定扫描操作所在的命名空间
            TEST_TABLE_NAME, // 参数2：表名，指定扫描操作的目标表
            Key.newBuilder().addBigInt(TEST_COLUMN_1_PK, TEST_VALUE_LONG).build(), // 参数3：分区键，使用Key构建器创建包含BigInt类型分区键的Key对象
            new ScanRange(null, null, false, false), // 参数4：扫描范围，创建ScanRange对象，起始和结束键均为null表示无范围限制，起始和结束都不包含边界
            new ArrayList<>(), // 参数5：排序列表，空列表表示不进行排序
            new ArrayList<>(), // 参数6：投影列列表，空列表表示返回所有列
            0); // 参数7：限制值，0表示不限制返回结果数量

    // Create expected result // 注释：创建预期的扫描结果对象，用于与实际结果进行比较
    Scan expectedResult = // 声明Scan类型的变量expectedResult，用于存储预期的扫描对象
        generateScanResult( // 调用辅助方法generateScanResult生成预期的扫描对象
            Key.newBuilder().addBigInt(TEST_COLUMN_1_PK, TEST_VALUE_LONG).build(), // 参数1：分区键，与实际扫描对象使用相同的分区键
            new ScanRange(null, null, false, false), // 参数2：扫描范围，与实际扫描对象使用相同的范围配置
            new ArrayList<>(), // 参数3：排序列表，与实际扫描对象使用相同的空排序列表
            new ArrayList<>(), // 参数4：投影列列表，与实际扫描对象使用相同的空投影列列表
            0); // 参数5：限制值，与实际扫描对象使用相同的0限制值

    // Compare Scan object // 注释：比较实际创建的Scan对象与预期的Scan对象是否一致
    assertThat(scan.toString()).isEqualTo(expectedResult.toString()); // 使用AssertJ断言验证实际扫描对象的字符串表示与预期扫描对象的字符串表示相等，确保对象属性完全一致
  }

  @Test // JUnit 5注解：标记该方法为测试方法，验证createScan方法在带有限制和投影列的场景下是否能正确创建Scan对象
  void createScan_scanWithLimitAndProjection_shouldCreateScanObjectWithLimitAndProjection() { // 测试方法：验证createScan方法在提供限制值和投影列时能正确创建包含这些配置的Scan对象

    // Create Scan Object // 注释：创建Scan对象，用于测试DAO的createScan方法
    Scan scan = // 声明Scan类型的变量scan，用于接收DAO创建的扫描对象
        this.dao.createScan( // 调用dao对象的createScan方法，创建扫描对象
            TEST_NAMESPACE, // 参数1：命名空间，指定扫描操作所在的命名空间
            TEST_TABLE_NAME, // 参数2：表名，指定扫描操作的目标表
            Key.newBuilder().addBigInt(TEST_COLUMN_1_PK, TEST_VALUE_LONG).build(), // 参数3：分区键，使用Key构建器创建包含BigInt类型分区键的Key对象
            new ScanRange(null, null, false, false), // 参数4：扫描范围，创建ScanRange对象，起始和结束键均为null表示无范围限制，起始和结束都不包含边界
            new ArrayList<>(), // 参数5：排序列表，空列表表示不进行排序
            Arrays.asList(TEST_COLUMN_4, TEST_COLUMN_5, TEST_COLUMN_6), // 参数6：投影列列表，指定只返回这三个列的数据
            5); // 参数7：限制值，5表示最多返回5条记录

    // Create expected result // 注释：创建预期的扫描结果对象，用于与实际结果进行比较
    Scan expectedResult = // 声明Scan类型的变量expectedResult，用于存储预期的扫描对象
        generateScanResult( // 调用辅助方法generateScanResult生成预期的扫描对象
            Key.newBuilder().addBigInt(TEST_COLUMN_1_PK, TEST_VALUE_LONG).build(), // 参数1：分区键，与实际扫描对象使用相同的分区键
            new ScanRange(null, null, false, false), // 参数2：扫描范围，与实际扫描对象使用相同的范围配置
            new ArrayList<>(), // 参数3：排序列表，与实际扫描对象使用相同的空排序列表
            Arrays.asList(TEST_COLUMN_4, TEST_COLUMN_5, TEST_COLUMN_6), // 参数4：投影列列表，与实际扫描对象使用相同的三个投影列
            5); // 参数5：限制值，与实际扫描对象使用相同的5限制值

    // Compare Scan object // 注释：比较实际创建的Scan对象与预期的Scan对象是否一致
    assertThat(scan.toString()).isEqualTo(expectedResult.toString()); // 使用AssertJ断言验证实际扫描对象的字符串表示与预期扫描对象的字符串表示相等，确保对象属性完全一致
  }

  @Test // JUnit 5注解：标记该方法为测试方法，验证createScan方法在带有扫描范围和排序的场景下是否能正确创建Scan对象
  void createScan_scanWithScanRangeAndOrder_shouldCreateScanObjectWithSortAndRange() { // 测试方法：验证createScan方法在提供扫描范围和排序配置时能正确创建包含这些配置的Scan对象

    // Create Scan Object // 注释：创建Scan对象，用于测试DAO的createScan方法
    Scan scan = // 声明Scan类型的变量scan，用于接收DAO创建的扫描对象
        this.dao.createScan( // 调用dao对象的createScan方法，创建扫描对象
            TEST_NAMESPACE, // 参数1：命名空间，指定扫描操作所在的命名空间
            TEST_TABLE_NAME, // 参数2：表名，指定扫描操作的目标表
            Key.newBuilder().addBigInt(TEST_COLUMN_1_PK, TEST_VALUE_LONG).build(), // 参数3：分区键，使用Key构建器创建包含BigInt类型分区键的Key对象
            new ScanRange( // 参数4：扫描范围，创建ScanRange对象，指定扫描的起始和结束边界
                Key.newBuilder().addInt(TEST_COLUMN_2_CK, TEST_VALUE_INT_MIN).build(), // 起始键：使用Key构建器创建包含Int类型聚类键的起始Key对象，值为TEST_VALUE_INT_MIN（1）
                Key.newBuilder().addInt(TEST_COLUMN_2_CK, TEST_VALUE_INT).build(), // 结束键：使用Key构建器创建包含Int类型聚类键的结束Key对象，值为TEST_VALUE_INT
                true, // 起始包含标志：true表示包含起始边界值
                false), // 结束包含标志：false表示不包含结束边界值
            Arrays.asList(Scan.Ordering.asc(TEST_COLUMN_2_CK)), // 参数5：排序列表，指定按TEST_COLUMN_2_CK列升序排序
            new ArrayList<>(), // 参数6：投影列列表，空列表表示返回所有列
            0); // 参数7：限制值，0表示不限制返回结果数量
    // Create expected result // 注释：创建预期的扫描结果对象，用于与实际结果进行比较
    Scan expectedResult = // 声明Scan类型的变量expectedResult，用于存储预期的扫描对象
        generateScanResult( // 调用辅助方法generateScanResult生成预期的扫描对象
            Key.newBuilder().addBigInt(TEST_COLUMN_1_PK, TEST_VALUE_LONG).build(), // 参数1：分区键，与实际扫描对象使用相同的分区键
            new ScanRange( // 参数2：扫描范围，与实际扫描对象使用相同的范围配置
                Key.newBuilder().addInt(TEST_COLUMN_2_CK, TEST_VALUE_INT_MIN).build(), // 起始键：与实际扫描对象使用相同的起始Key对象
                Key.newBuilder().addInt(TEST_COLUMN_2_CK, TEST_VALUE_INT).build(), // 结束键：与实际扫描对象使用相同的结束Key对象
                true, // 起始包含标志：与实际扫描对象使用相同的true值
                false), // 结束包含标志：与实际扫描对象使用相同的false值
            Arrays.asList(Scan.Ordering.asc(TEST_COLUMN_2_CK)), // 参数3：排序列表，与实际扫描对象使用相同的升序排序配置
            new ArrayList<>(), // 参数4：投影列列表，与实际扫描对象使用相同的空投影列列表
            0); // 参数5：限制值，与实际扫描对象使用相同的0限制值
    // Compare Scan object // 注释：比较实际创建的Scan对象与预期的Scan对象是否一致
    assertThat(scan.toString()).isEqualTo(expectedResult.toString()); // 使用AssertJ断言验证实际扫描对象的字符串表示与预期扫描对象的字符串表示相等，确保对象属性完全一致
  }

  @Test // JUnit 5注解：标记该方法为测试方法，验证createScan方法在没有分区键的场景下是否能正确创建ScanAll对象
  void createScan_scanWithoutPartitionKey_shouldCreateScanAllObject() { // 测试方法：验证createScan方法在未提供分区键时能正确创建ScanAll对象（全表扫描对象）

    // Create Scan Object // 注释：创建Scan对象，用于测试DAO的createScan方法
    Scan scan = // 声明Scan类型的变量scan，用于接收DAO创建的扫描对象
        this.dao.createScan( // 调用dao对象的createScan方法，创建扫描对象
            TEST_NAMESPACE, // 参数1：命名空间，指定扫描操作所在的命名空间
            TEST_TABLE_NAME, // 参数2：表名，指定扫描操作的目标表
            null, // 参数3：分区键，null表示不指定分区键，触发创建ScanAll对象
            new ScanRange(null, null, false, false), // 参数4：扫描范围，创建ScanRange对象，起始和结束键均为null表示无范围限制，起始和结束都不包含边界
            new ArrayList<>(), // 参数5：排序列表，空列表表示不进行排序
            new ArrayList<>(), // 参数6：投影列列表，空列表表示返回所有列
            0); // 参数7：限制值，0表示不限制返回结果数量

    // Create expected result // 注释：创建预期的扫描结果对象，用于与实际结果进行比较
    Scan expectedResult = generateScanAllResult(new ArrayList<>(), 0); // 调用辅助方法generateScanAllResult生成预期的ScanAll对象，使用空投影列列表和0限制值

    // Compare ScanAll object // 注释：比较实际创建的ScanAll对象与预期的ScanAll对象是否一致
    assertThat(scan.toString()).isEqualTo(expectedResult.toString()); // 使用AssertJ断言验证实际扫描对象的字符串表示与预期扫描对象的字符串表示相等，确保对象属性完全一致
  }

  @Test // JUnit 5注解：标记该方法为测试方法，验证createScan方法在创建ScanAll对象时是否能正确应用限制和投影列配置
  void createScan_scanAllWithLimitAndProjection_shouldCreateScanAllObjectWithLimitAndProjection() { // 测试方法：验证createScan方法在未提供分区键但提供限制值和投影列时能正确创建包含这些配置的ScanAll对象

    // Create Scan Object // 注释：创建Scan对象，用于测试DAO的createScan方法
    Scan scan = // 声明Scan类型的变量scan，用于接收DAO创建的扫描对象
        this.dao.createScan( // 调用dao对象的createScan方法，创建扫描对象
            TEST_NAMESPACE, // 参数1：命名空间，指定扫描操作所在的命名空间
            TEST_TABLE_NAME, // 参数2：表名，指定扫描操作的目标表
            null, // 参数3：分区键，null表示不指定分区键，触发创建ScanAll对象
            new ScanRange(null, null, false, false), // 参数4：扫描范围，创建ScanRange对象，起始和结束键均为null表示无范围限制，起始和结束都不包含边界
            new ArrayList<>(), // 参数5：排序列表，空列表表示不进行排序
            Arrays.asList(TEST_COLUMN_4, TEST_COLUMN_5, TEST_COLUMN_6), // 参数6：投影列列表，指定只返回这三个列的数据
            5); // 参数7：限制值，5表示最多返回5条记录

    // Create expected result // 注释：创建预期的扫描结果对象，用于与实际结果进行比较
    Scan expectedResult = // 声明Scan类型的变量expectedResult，用于存储预期的扫描对象
        generateScanAllResult(Arrays.asList(TEST_COLUMN_4, TEST_COLUMN_5, TEST_COLUMN_6), 5); // 调用辅助方法generateScanAllResult生成预期的ScanAll对象，使用三个投影列和5限制值

    // Compare ScanAll object // 注释：比较实际创建的ScanAll对象与预期的ScanAll对象是否一致
    assertThat(scan.toString()).isEqualTo(expectedResult.toString()); // 使用AssertJ断言验证实际扫描对象的字符串表示与预期扫描对象的字符串表示相等，确保对象属性完全一致
  }

  /**
   * Create Scan Object // 创建Scan对象的辅助方法注释，用于生成预期的Scan对象
   *
   * @param partitionKey Partition key used in ScalarDB scan // 参数说明：ScalarDB扫描中使用的分区键
   * @param range Optional range to set ScalarDB scan start and end values // 参数说明：可选的扫描范围，用于设置ScalarDB扫描的起始和结束值
   * @param sorts Optional scan clustering key sorting values // 参数说明：可选的扫描聚类键排序值列表
   * @param projections List of column projection to use during scan // 参数说明：扫描过程中使用的列投影列表
   * @param limit Scan limit value // 参数说明：扫描限制值，控制返回结果的最大数量
   * @return ScalarDB scan instance // 返回值说明：ScalarDB扫描实例
   */
  private Scan generateScanResult( // 私有辅助方法：生成预期的Scan对象，用于测试验证，模拟ScalarDbDao.createScan方法的构建逻辑
      Key partitionKey, // 参数1：分区键，用于指定扫描的分区
      ScanRange range, // 参数2：扫描范围，包含起始和结束键及其包含标志
      List<Scan.Ordering> sorts, // 参数3：排序列表，指定聚类键的排序方式
      List<String> projections, // 参数4：投影列列表，指定需要返回的列
      int limit) { // 参数5：限制值，指定返回结果的最大数量
    ScanBuilder.BuildableScan scan = // 声明BuildableScan类型的变量scan，用于构建扫描对象
        Scan.newBuilder() // 调用Scan的静态方法newBuilder创建扫描构建器
            .namespace(TEST_NAMESPACE) // 设置命名空间为测试命名空间
            .table(TEST_TABLE_NAME) // 设置表名为测试表名
            .partitionKey(partitionKey); // 设置分区键为传入的partitionKey参数

    // Set boundary start // 注释：设置扫描的起始边界
    if (range.getScanStartKey() != null) { // 检查扫描范围的起始键是否不为null
      scan.start(range.getScanStartKey(), range.isStartInclusive()); // 如果起始键不为null，则设置扫描的起始键和起始包含标志
    } // 结束if语句块

    // with end // 注释：设置扫描的结束边界
    if (range.getScanEndKey() != null) { // 检查扫描范围的结束键是否不为null
      scan.end(range.getScanEndKey(), range.isEndInclusive()); // 如果结束键不为null，则设置扫描的结束键和结束包含标志
    } // 结束if语句块

    // clustering order // 注释：设置聚类键的排序顺序
    for (Scan.Ordering sort : sorts) { // 遍历排序列表中的每个排序规则
      scan.ordering(sort); // 将每个排序规则应用到扫描对象上
    } // 结束for循环

    // projections // 注释：设置投影列
    if (projections != null && !projections.isEmpty()) { // 检查投影列列表不为null且不为空
      scan.projections(projections); // 如果投影列列表有效，则设置扫描返回的列
    } // 结束if语句块

    // limit // 注释：设置扫描限制值
    if (limit > 0) { // 检查限制值是否大于0
      scan.limit(limit); // 如果限制值大于0，则设置扫描返回结果的最大数量
    } // 结束if语句块
    return scan.build(); // 构建并返回最终的Scan对象
  }

  /**
   * Create ScanAll Object // 创建ScanAll对象的辅助方法注释，用于生成预期的ScanAll对象
   *
   * @param projections List of column projection to use during scan // 参数说明：扫描过程中使用的列投影列表
   * @param limit Scan limit value // 参数说明：扫描限制值，控制返回结果的最大数量
   * @return ScalarDB scan instance // 返回值说明：ScalarDB扫描实例（ScanAll类型）
   */
  private Scan generateScanAllResult(List<String> projections, int limit) { // 私有辅助方法：生成预期的ScanAll对象，用于测试验证，模拟全表扫描的构建逻辑
    ScanBuilder.BuildableScanAll scan = // 声明BuildableScanAll类型的变量scan，用于构建全表扫描对象
        Scan.newBuilder().namespace(TEST_NAMESPACE).table(TEST_TABLE_NAME).all(); // 调用Scan的静态方法newBuilder创建扫描构建器，设置命名空间、表名，并调用all()方法创建全表扫描

    // projections // 注释：设置投影列
    if (projections != null && !projections.isEmpty()) { // 检查投影列列表不为null且不为空
      scan.projections(projections); // 如果投影列列表有效，则设置扫描返回的列
    } // 结束if语句块

    // limit // 注释：设置扫描限制值
    if (limit > 0) { // 检查限制值是否大于0
      scan.limit(limit); // 如果限制值大于0，则设置扫描返回结果的最大数量
    } // 结束if语句块
    return scan.build(); // 构建并返回最终的ScanAll对象
  }
} // 结束ScalarDbDaoTest类的定义
