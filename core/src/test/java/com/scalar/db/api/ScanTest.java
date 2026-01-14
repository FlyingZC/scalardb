package com.scalar.db.api; // 定义Scan操作所在的API包路径

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于验证测试结果
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ的异常断言静态方法，用于验证异常抛出

import com.google.common.collect.ImmutableMap; // 导入Google Guava的不可变Map类，用于存储不可变的键值对集合
import com.scalar.db.api.Selection.Conjunction; // 导入Selection接口的Conjunction类，表示逻辑与(AND)条件组合
import com.scalar.db.io.Key; // 导入ScalarDB的Key类，用于表示数据库的主键或索引键
import java.util.Collections; // 导入Java标准库的Collections工具类，用于创建不可变集合
import java.util.Optional; // 导入Java标准库的Optional类，用于包装可能为null的值，避免空指针异常
import org.assertj.core.api.Assertions; // 导入AssertJ的核心断言类，提供丰富的断言方法
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，标记测试方法

public class ScanTest { // Scan操作单元测试类，用于验证Scan API的各种功能和行为，包括构造函数、setter方法、equals/hashCode、条件判断等
  private static final String ANY_NAMESPACE = "namespace"; // 定义测试用的命名空间常量，用于标识数据库的逻辑命名空间
  private static final String ANY_TABLE = "table"; // 定义测试用的表名常量，用于标识数据库中的具体表
  private static final String ANY_NAME_1 = "name1"; // 定义测试用的列名常量1，用于构建Key或条件表达式
  private static final String ANY_NAME_2 = "name2"; // 定义测试用的列名常量2，用于构建Key或条件表达式
  private static final String ANY_TEXT_1 = "text1"; // 定义测试用的文本值常量1，用于构建Key或条件表达式的值
  private static final String ANY_TEXT_2 = "text2"; // 定义测试用的文本值常量2，用于构建Key或条件表达式的值
  private static final String ANY_TEXT_3 = "text3"; // 定义测试用的文本值常量3，用于构建Key或条件表达式的值
  private static final String ANY_TEXT_4 = "text4"; // 定义测试用的文本值常量4，用于构建Key或条件表达式的值

  private Scan prepareScan() { // 准备一个标准的Scan对象，用于测试，包含分区键、聚类键范围、投影列、排序和限制条件
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用列名name1和值text1
    Key startClusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建起始聚类键，使用列名name2和值text2，用于定义扫描范围的起始点
    Key endClusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_3); // 创建结束聚类键，使用列名name2和值text3，用于定义扫描范围的结束点
    Scan.Ordering ordering = Scan.Ordering.asc(ANY_NAME_2); // 创建排序规则，按列name2升序排列

    return new Scan(partitionKey) // 创建Scan对象，传入分区键
        .withStart(startClusteringKey, false) // 设置起始聚类键，false表示不包含起始值(开区间)
        .withEnd(endClusteringKey, false) // 设置结束聚类键，false表示不包含结束值(开区间)
        .withProjection(ANY_NAME_1) // 设置投影列，只返回name1列的数据
        .withOrdering(ordering) // 设置排序规则
        .withLimit(100); // 设置结果集限制，最多返回100条记录
  }

  private Scan prepareAnotherScan() { // 准备另一个Scan对象，用于测试不同对象之间的比较，结束聚类键使用不同的值
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用列名name1和值text1
    Key startClusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建起始聚类键，使用列名name2和值text2
    Key endClusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_4); // 创建结束聚类键，使用列名name2和值text4(与prepareScan不同)
    Scan.Ordering ordering = Scan.Ordering.asc(ANY_NAME_2); // 创建排序规则，按列name2升序排列

    return new Scan(partitionKey) // 创建Scan对象，传入分区键
        .withStart(startClusteringKey, false) // 设置起始聚类键，false表示不包含起始值
        .withEnd(endClusteringKey, false) // 设置结束聚类键，false表示不包含结束值
        .withProjection(ANY_NAME_1) // 设置投影列，只返回name1列的数据
        .withOrdering(ordering) // 设置排序规则
        .withLimit(100); // 设置结果集限制，最多返回100条记录
  }

  private Scan prepareScanWithCondition(ConditionalExpression condition) { // 准备带有条件表达式的Scan对象，用于测试条件筛选功能
    return Scan.newBuilder() // 使用Builder模式创建Scan对象
        .namespace(ANY_NAMESPACE) // 设置命名空间
        .table(ANY_TABLE) // 设置表名
        .all() // 扫描所有记录(不指定分区键)
        .where(condition) // 设置WHERE条件表达式
        .ordering(Scan.Ordering.asc(ANY_NAME_2)) // 设置排序规则，按列name2升序排列
        .limit(100) // 设置结果集限制，最多返回100条记录
        .build(); // 构建Scan对象
  }

  private Conjunction prepareConjunction() { // 准备一个Conjunction(逻辑与)条件，包含两个相等条件，用于测试条件组合
    return Conjunction.of( // 创建Conjunction对象，表示逻辑与(AND)关系
        ConditionBuilder.column(ANY_NAME_1).isEqualToText(ANY_TEXT_1), // 构建条件：name1列等于text1
        ConditionBuilder.column(ANY_NAME_2).isEqualToText(ANY_TEXT_1)); // 构建条件：name2列等于text1
  }

  private Conjunction prepareAnotherConjunction() { // 准备另一个Conjunction条件，第二个条件的值不同，用于测试条件比较
    return Conjunction.of( // 创建Conjunction对象，表示逻辑与(AND)关系
        ConditionBuilder.column(ANY_NAME_1).isEqualToText(ANY_TEXT_1), // 构建条件：name1列等于text1
        ConditionBuilder.column(ANY_NAME_2).isEqualToText(ANY_TEXT_2)); // 构建条件：name2列等于text2(与prepareConjunction不同)
  }

  private Conjunction prepareConjunctionWithDifferentConditionOrder() { // 准备一个条件顺序不同的Conjunction，用于测试条件顺序对equals的影响
    return Conjunction.of( // 创建Conjunction对象，表示逻辑与(AND)关系
        ConditionBuilder.column(ANY_NAME_2).isEqualToText(ANY_TEXT_1), // 构建条件：name2列等于text1(顺序与prepareConjunction不同)
        ConditionBuilder.column(ANY_NAME_1).isEqualToText(ANY_TEXT_1)); // 构建条件：name1列等于text1(顺序与prepareConjunction不同)
  }

  @Test // 标记为JUnit测试方法
  public void constructorAndSetters_AllSet_ShouldGetWhatsSet() { // 测试构造函数和所有setter方法，验证设置的值能够正确获取
    // Arrange // 准备阶段：设置测试数据和预期结果
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用列名name1和值text1
    Key startClusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建起始聚类键，使用列名name2和值text2
    Key endClusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_3); // 创建结束聚类键，使用列名name2和值text3
    Scan.Ordering ordering = Scan.Ordering.asc(ANY_NAME_2); // 创建排序规则，按列name2升序排列

    // Act // 执行阶段：调用被测试的方法
    Scan scan = // 创建Scan对象并链式调用各种setter方法
        new Scan(partitionKey) // 创建Scan对象，传入分区键
            .withStart(startClusteringKey, false) // 设置起始聚类键，false表示不包含起始值
            .withEnd(endClusteringKey, false) // 设置结束聚类键，false表示不包含结束值
            .withProjection(ANY_NAME_1) // 设置投影列，只返回name1列的数据
            .withOrdering(ordering) // 设置排序规则
            .withLimit(100); // 设置结果集限制，最多返回100条记录

    // Assert // 断言阶段：验证实际结果与预期结果是否一致
    Assertions.<Key>assertThat(scan.getPartitionKey()).isEqualTo(partitionKey); // 验证分区键是否正确
    assertThat(scan.getStartClusteringKey()).isEqualTo(Optional.of(startClusteringKey)); // 验证起始聚类键是否正确
    assertThat(scan.getEndClusteringKey()).isEqualTo(Optional.of(endClusteringKey)); // 验证结束聚类键是否正确
    assertThat(scan.getProjections()).isEqualTo(Collections.singletonList(ANY_NAME_1)); // 验证投影列是否正确
    assertThat(scan.getStartInclusive()).isFalse(); // 验证起始是否包含标志是否为false
    assertThat(scan.getEndInclusive()).isFalse(); // 验证结束是否包含标志是否为false
    assertThat(scan.getOrderings()).isEqualTo(Collections.singletonList(ordering)); // 验证排序规则是否正确
    assertThat(scan.getLimit()).isEqualTo(100); // 验证限制数量是否正确
  }

  @Test // 标记为JUnit测试方法
  public void constructor_NullGiven_ShouldThrowNullPointerException() { // 测试构造函数传入null时是否抛出NullPointerException
    // Act Assert // 执行和断言阶段：验证异常是否被正确抛出
    assertThatThrownBy(() -> new Scan((Key) null)).isInstanceOf(NullPointerException.class); // 验证传入null分区键时抛出NullPointerException
  }

  @Test // 标记为JUnit测试方法
  public void constructor_ScanGiven_ShouldCopyProperly() { // 测试复制构造函数，验证Scan对象能够被正确复制
    // Arrange // 准备阶段：创建一个Scan对象
    Scan scan = // 创建Scan对象并设置各种属性
        prepareScan() // 调用prepareScan方法获取基础Scan对象
            .withLimit(100) // 设置限制数量为100
            .withConsistency(Consistency.EVENTUAL) // 设置一致性级别为EVENTUAL(最终一致性)
            .forNamespace("n1") // 设置命名空间为n1
            .forTable("t1"); // 设置表名为t1

    // Act // 执行阶段：使用复制构造函数创建新对象
    Scan actual = new Scan(scan); // 使用复制构造函数，基于scan对象创建新的Scan对象

    // Assert // 断言阶段：验证复制的对象与原对象相等
    assertThat(actual).isEqualTo(scan); // 验证复制的对象与原对象相等
  }

  @Test // 标记为JUnit测试方法
  public void equals_SameInstanceGiven_ShouldReturnTrue() { // 测试equals方法，验证同一实例的equals返回true
    // Arrange // 准备阶段：创建一个Scan对象
    Scan scan = prepareScan(); // 调用prepareScan方法获取Scan对象

    // Act // 执行阶段：调用equals方法比较同一实例
    @SuppressWarnings("SelfEquals") // 抑制编译器警告，表示这是有意测试自比较
    boolean ret = scan.equals(scan); // 调用equals方法比较scan对象与自身

    // Assert // 断言阶段：验证结果为true
    assertThat(ret).isTrue(); // 验证equals方法返回true
  }

  @Test // 标记为JUnit测试方法
  public void equals_SameScanGiven_ShouldReturnTrue() { // 测试equals方法，验证相同配置的不同Scan对象的equals返回true
    // Arrange // 准备阶段：创建两个相同配置的Scan对象
    Scan scan = prepareScan(); // 创建第一个Scan对象
    Scan another = prepareScan(); // 创建第二个Scan对象，配置相同

    // Act // 执行阶段：调用equals方法比较两个对象
    boolean ret = scan.equals(another); // 调用equals方法比较scan和another对象

    // Assert // 断言阶段：验证结果为true且hashCode相同
    assertThat(ret).isTrue(); // 验证equals方法返回true
    assertThat(scan.hashCode()).isEqualTo(another.hashCode()); // 验证两个对象的hashCode相同
  }

  @Test // 标记为JUnit测试方法
  public void equals_ScanWithDifferentClusteringKeyGiven_ShouldReturnFalse() { // 测试equals方法，验证不同聚类键的Scan对象的equals返回false
    // Arrange // 准备阶段：创建两个不同聚类键的Scan对象
    Scan scan = prepareScan(); // 创建第一个Scan对象
    Scan another = prepareAnotherScan(); // 创建第二个Scan对象，聚类键不同

    // Act // 执行阶段：调用equals方法比较两个对象
    boolean ret = scan.equals(another); // 调用equals方法比较scan和another对象

    // Assert // 断言阶段：验证结果为false
    assertThat(ret).isFalse(); // 验证equals方法返回false
  }

  @Test // 标记为JUnit测试方法
  public void equals_ScanWithDifferentOrderingGiven_ShouldReturnFalse() { // 测试equals方法，验证不同排序规则的Scan对象的equals返回false
    // Arrange // 准备阶段：创建两个不同排序规则的Scan对象
    Scan scan = prepareScan(); // 创建第一个Scan对象
    scan.withOrdering(Scan.Ordering.desc(ANY_NAME_2)); // 设置降序排序
    Scan another = prepareScan(); // 创建第二个Scan对象
    another.withOrdering(Scan.Ordering.asc(ANY_NAME_2)); // 设置升序排序

    // Act // 执行阶段：调用equals方法比较两个对象
    boolean ret = scan.equals(another); // 调用equals方法比较scan和another对象

    // Assert // 断言阶段：验证结果为false
    assertThat(ret).isFalse(); // 验证equals方法返回false
  }

  @Test // 标记为JUnit测试方法
  public void equals_ScanWithDifferentLimitGiven_ShouldReturnFalse() { // 测试equals方法，验证不同限制数量的Scan对象的equals返回false
    // Arrange // 准备阶段：创建两个不同限制数量的Scan对象
    Scan scan = prepareScan(); // 创建第一个Scan对象
    scan.withLimit(10); // 设置限制数量为10
    Scan another = prepareScan(); // 创建第二个Scan对象
    another.withLimit(100); // 设置限制数量为100

    // Act // 执行阶段：调用equals方法比较两个对象
    boolean ret = scan.equals(another); // 调用equals方法比较scan和another对象

    // Assert // 断言阶段：验证结果为false
    assertThat(ret).isFalse(); // 验证equals方法返回false
  }

  @Test // 标记为JUnit测试方法
  public void equals_ScanWithDifferentConjunctionsGiven_ShouldReturnFalse() { // 测试equals方法，验证不同条件表达式的Scan对象的equals返回false
    // Arrange // 准备阶段：创建两个不同条件表达式的Scan对象
    Scan scan = // 创建第一个Scan对象，条件为name1等于text1
        prepareScanWithCondition(ConditionBuilder.column(ANY_NAME_1).isEqualToText(ANY_TEXT_1));
    Scan another = // 创建第二个Scan对象，条件为name1等于text2
        prepareScanWithCondition(ConditionBuilder.column(ANY_NAME_1).isEqualToText(ANY_TEXT_2));

    // Act // 执行阶段：调用equals方法比较两个对象
    boolean ret = scan.equals(another); // 调用equals方法比较scan和another对象

    // Assert // 断言阶段：验证结果为false
    assertThat(ret).isFalse(); // 验证equals方法返回false
  }

  @Test // 标记为JUnit测试方法
  public void equals_SameConjunctionInstanceGiven_ShouldReturnTrue() { // 测试Conjunction的equals方法，验证同一实例的equals返回true
    // Arrange // 准备阶段：创建一个Conjunction对象
    Conjunction conjunction = prepareConjunction(); // 调用prepareConjunction方法获取Conjunction对象

    // Act // 执行阶段：调用equals方法比较同一实例
    @SuppressWarnings("SelfEquals") // 抑制编译器警告，表示这是有意测试自比较
    boolean ret = conjunction.equals(conjunction); // 调用equals方法比较conjunction对象与自身

    // Assert // 断言阶段：验证结果为true
    assertThat(ret).isTrue(); // 验证equals方法返回true
  }

  @Test // 标记为JUnit测试方法
  public void equals_SameConjunctionGiven_ShouldReturnTrue() { // 测试Conjunction的equals方法，验证相同配置的不同Conjunction对象的equals返回true
    // Arrange // 准备阶段：创建两个相同配置的Conjunction对象
    Conjunction conjunction = prepareConjunction(); // 创建第一个Conjunction对象
    Conjunction another = prepareConjunction(); // 创建第二个Conjunction对象，配置相同

    // Act // 执行阶段：调用equals方法比较两个对象
    boolean ret = conjunction.equals(another); // 调用equals方法比较conjunction和another对象

    // Assert // 断言阶段：验证结果为true且hashCode相同
    assertThat(ret).isTrue(); // 验证equals方法返回true
    assertThat(conjunction.hashCode()).isEqualTo(another.hashCode()); // 验证两个对象的hashCode相同
  }

  @Test // 标记为JUnit测试方法
  public void equals_ConjunctionWithDifferentConditionGiven_ShouldReturnFalse() { // 测试Conjunction的equals方法，验证不同条件的Conjunction对象的equals返回false
    // Arrange // 准备阶段：创建两个不同条件的Conjunction对象
    Conjunction conjunction = prepareConjunction(); // 创建第一个Conjunction对象
    Conjunction another = prepareAnotherConjunction(); // 创建第二个Conjunction对象，条件不同

    // Act // 执行阶段：调用equals方法比较两个对象
    boolean ret = conjunction.equals(another); // 调用equals方法比较conjunction和another对象

    // Assert // 断言阶段：验证结果为false
    assertThat(ret).isFalse(); // 验证equals方法返回false
  }

  @Test // 标记为JUnit测试方法
  public void equals_ConjunctionWithDifferentConditionOrderGiven_ShouldReturnTrue() { // 测试Conjunction的equals方法，验证条件顺序不同但内容相同的Conjunction对象的equals返回true
    // Arrange // 准备阶段：创建两个条件顺序不同的Conjunction对象
    Conjunction conjunction = prepareConjunction(); // 创建第一个Conjunction对象
    Conjunction another = prepareConjunctionWithDifferentConditionOrder(); // 创建第二个Conjunction对象，条件顺序不同

    // Act // 执行阶段：调用equals方法比较两个对象
    boolean ret = conjunction.equals(another); // 调用equals方法比较conjunction和another对象

    // Assert // 断言阶段：验证结果为true，因为Conjunction的equals应该忽略条件顺序
    assertThat(ret).isTrue(); // 验证equals方法返回true
  }

  @Test // 标记为JUnit测试方法
  public void getAttribute_ShouldReturnProperValues() { // 测试getAttribute方法，验证能够正确获取设置的属性值
    // Arrange // 准备阶段：创建三个不同类型的Scan对象并设置属性
    Scan scan = // 创建使用分区键的Scan对象
        Scan.newBuilder()
            .namespace("ns") // 设置命名空间为ns
            .table("tbl") // 设置表名为tbl
            .partitionKey(Key.ofText("pk", "pv")) // 设置分区键
            .attribute("a1", "v1") // 设置单个属性a1的值为v1
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 批量设置属性a2和a3
            .build(); // 构建Scan对象
    Scan scanAll = // 创建扫描所有记录的Scan对象
        Scan.newBuilder()
            .namespace("ns") // 设置命名空间为ns
            .table("tbl") // 设置表名为tbl
            .all() // 扫描所有记录
            .attribute("a1", "v1") // 设置单个属性a1的值为v1
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 批量设置属性a2和a3
            .build(); // 构建Scan对象
    Scan scanWithIndex = // 创建使用索引键的Scan对象
        Scan.newBuilder()
            .namespace("ns") // 设置命名空间为ns
            .table("tbl") // 设置表名为tbl
            .indexKey(Key.ofText("pk", "pv")) // 设置索引键
            .attribute("a1", "v1") // 设置单个属性a1的值为v1
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 批量设置属性a2和a3
            .build(); // 构建Scan对象

    // Act Assert // 执行和断言阶段：验证所有对象的属性都能正确获取
    assertThat(scan.getAttribute("a1")).hasValue("v1"); // 验证scan对象的a1属性值为v1
    assertThat(scan.getAttribute("a2")).hasValue("v2"); // 验证scan对象的a2属性值为v2
    assertThat(scan.getAttribute("a3")).hasValue("v3"); // 验证scan对象的a3属性值为v3
    assertThat(scan.getAttributes()).isEqualTo(ImmutableMap.of("a1", "v1", "a2", "v2", "a3", "v3")); // 验证scan对象的所有属性

    assertThat(scanAll.getAttribute("a1")).hasValue("v1"); // 验证scanAll对象的a1属性值为v1
    assertThat(scanAll.getAttribute("a2")).hasValue("v2"); // 验证scanAll对象的a2属性值为v2
    assertThat(scanAll.getAttribute("a3")).hasValue("v3"); // 验证scanAll对象的action3属性值为v3
    assertThat(scanAll.getAttributes()) // 验证scanAll对象的所有属性
        .isEqualTo(ImmutableMap.of("a1", "a1", "a2", "v2", "a3", "v3"));

    assertThat(scanWithIndex.getAttribute("a1")).hasValue("v1"); // 验证scanWithIndex对象的a1属性值为v1
    assertThat(scanWithIndex.getAttribute("a2")).hasValue("v�2"); // 验证scanWithIndex对象的a2属性值为v2
    assertThat(scanWithIndex.getAttribute("a3")).hasValue("v3"); // 验证scanWithIndex对象的a3属性值为v3
    assertThat(scanWithIndex.getAttributes()) // 验证scanWithIndex对象的所有属性
        .isEqualTo(ImmutableMap.of("a1", "v1", "a2", "v2", "a3", "v3"));
  }
}