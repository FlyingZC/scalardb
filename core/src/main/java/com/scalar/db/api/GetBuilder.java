package com.scalar.db.api;

import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.scalar.db.api.OperationBuilder.AbacReadTagAttribute;
import com.scalar.db.api.OperationBuilder.And;
import com.scalar.db.api.OperationBuilder.Attribute;
import com.scalar.db.api.OperationBuilder.Buildable;
import com.scalar.db.api.OperationBuilder.ClearAbacReadTagAttribute;
import com.scalar.db.api.OperationBuilder.ClearAttribute;
import com.scalar.db.api.OperationBuilder.ClearClusteringKey;
import com.scalar.db.api.OperationBuilder.ClearConditions;
import com.scalar.db.api.OperationBuilder.ClearNamespace;
import com.scalar.db.api.OperationBuilder.ClearProjections;
import com.scalar.db.api.OperationBuilder.ClusteringKey;
import com.scalar.db.api.OperationBuilder.Consistency;
import com.scalar.db.api.OperationBuilder.IndexKey;
import com.scalar.db.api.OperationBuilder.Or;
import com.scalar.db.api.OperationBuilder.PartitionKey;
import com.scalar.db.api.OperationBuilder.PartitionKeyBuilder;
import com.scalar.db.api.OperationBuilder.Projection;
import com.scalar.db.api.OperationBuilder.TableBuilder;
import com.scalar.db.api.OperationBuilder.WhereAnd;
import com.scalar.db.api.OperationBuilder.WhereOr;
import com.scalar.db.api.Selection.Conjunction;
import com.scalar.db.common.CoreError;
import com.scalar.db.io.Key;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.annotation.Nullable;

public class GetBuilder extends SelectionBuilder { // GetBuilder是用于构建Get操作(读取操作)的建造者类，继承自SelectionBuilder，提供流式API来构建Get查询对象

  public static class Namespace // 内部类Namespace，用于指定命名空间，实现Namespace和Table接口，支持链式调用
      implements OperationBuilder.Namespace<Table>, OperationBuilder.Table<PartitionKeyOrIndexKey> {

    Namespace() {} // 私有构造函数，防止外部直接实例化

    @Override
    public Table namespace(String namespaceName) { // 设置命名空间名称，返回Table对象继续构建
      checkNotNull(namespaceName); // 检查命名空间名称不为空
      return new Table(namespaceName); // 创建并返回Table对象
    }

    @Override
    public PartitionKeyOrIndexKey table(String tableName) { // 设置表名，返回PartitionKeyOrIndexKey对象继续构建
      checkNotNull(tableName); // 检查表名不为空
      return new PartitionKeyOrIndexKey(null, tableName); // 创建并返回PartitionKeyOrIndexKey对象，命名空间为null
    }
  }

  public static class Table extends TableBuilder<PartitionKeyOrIndexKey> { // 内部类Table，用于指定表名，继承自TableBuilder

    private Table(String namespaceName) { // 私有构造函数，初始化命名空间名称
      super(namespaceName); // 调用父类构造函数设置命名空间
    }

    @Override
    public PartitionKeyOrIndexKey table(String tableName) { // 设置表名，返回PartitionKeyOrIndexKey对象继续构建
      checkNotNull(tableName); // 检查表名不为空
      return new PartitionKeyOrIndexKey(namespace, tableName); // 创建并返回PartitionKeyOrIndexKey对象
    }
  }

  public static class PartitionKeyOrIndexKey // 内部类PartitionKeyOrIndexKey，用于指定分区键或索引键，支持两种查询方式
      extends PartitionKeyBuilder<BuildableGetWithPartitionKey> // 继承PartitionKeyBuilder，支持分区键构建
      implements IndexKey<BuildableGetWithIndex> { // 实现IndexKey接口，支持索引键构建

    private PartitionKeyOrIndexKey(@Nullable String namespace, String table) { // 私有构造函数，初始化命名空间和表名
      super(namespace, table); // 调用父类构造函数设置命名空间和表名
    }

    @Override
    public BuildableGetWithPartitionKey partitionKey(Key partitionKey) { // 设置分区键，返回可构建的Get对象
      checkNotNull(partitionKey); // 检查分区键不为空
      return new BuildableGetWithPartitionKey(namespaceName, tableName, partitionKey); // 创建并返回BuildableGetWithPartitionKey对象
    }

    @Override
    public BuildableGetWithIndex indexKey(Key indexKey) { // 设置索引键，返回可构建的GetWithIndex对象
      return new BuildableGetWithIndex(namespaceName, tableName, indexKey); // 创建并返回BuildableGetWithIndex对象
    }
  }

  public static class BuildableGet extends Buildable<Get> // 内部类BuildableGet，可构建的Get对象，实现多个接口支持链式调用
      implements ClusteringKey<BuildableGet>, // 实现ClusteringKey接口，支持设置聚类键
          Consistency<BuildableGet>, // 实现Consistency接口，支持设置一致性级别
          Projection<BuildableGet>, // 实现Projection接口，支持设置投影字段
          Attribute<BuildableGet>, // 实现Attribute接口，支持设置属性
          AbacReadTagAttribute<BuildableGet> { // 实现AbacReadTagAttribute接口，支持设置ABAC读取标签
    final List<String> projections = new ArrayList<>(); // 投影字段列表，用于指定要返回的列
    @Nullable Key clusteringKey; // 聚类键，可为空，用于定位分区内的记录
    @Nullable com.scalar.db.api.Consistency consistency; // 一致性级别，可为空，决定读取的一致性保证
    final Map<String, String> attributes = new HashMap<>(); // 属性映射，用于存储额外的操作属性

    private BuildableGet(@Nullable String namespace, String table, Key partitionKey) { // 私有构造函数，初始化命名空间、表名和分区键
      super(namespace, table, partitionKey); // 调用父类构造函数设置基本参数
    }

    private BuildableGet(BuildableGet buildable) { // 复制构造函数，用于从现有BuildableGet创建新对象
      this(buildable.namespaceName, buildable.tableName, buildable.partitionKey); // 调用构造函数初始化基本参数
      this.clusteringKey = buildable.clusteringKey; // 复制聚类键
      this.projections.addAll(buildable.projections); // 复制投影字段列表
      this.consistency = buildable.consistency; // 复制一致性级别
    }

    @Override
    public BuildableGet clusteringKey(Key clusteringKey) { // 设置聚类键
      checkNotNull(clusteringKey); // 检查聚类键不为空
      this.clusteringKey = clusteringKey; // 设置聚类键值
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGet projection(String projection) { // 添加单个投影字段
      checkNotNull(projection); // 检查投影字段不为空
      projections.add(projection); // 将投影字段添加到列表
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGet projections(Collection<String> projections) { // 添加多个投影字段
      checkNotNull(projections); // 检查投影集合不为空
      this.projections.addAll(projections); // 将所有投影字段添加到列表
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGet projections(String... projections) { // 添加多个投影字段（可变参数）
      return projections(Arrays.asList(projections)); // 转换为列表后调用projections方法
    }

    @Override
    public BuildableGet consistency(com.scalar.db.api.Consistency consistency) { // 设置一致性级别
      checkNotNull(consistency); // 检查一致性级别不为空
      this.consistency = consistency; // 设置一致性级别
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGet attribute(String name, String value) { // 添加单个属性
      checkNotNull(name); // 检查属性名不为空
      checkNotNull(value); // 检查属性值不为空
      attributes.put(name, value); // 将属性添加到映射中
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGet attributes(Map<String, String> attributes) { // 添加多个属性
      checkNotNull(attributes); // 检查属性映射不为空
      this.attributes.putAll(attributes); // 将所有属性添加到映射中
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGet readTag(String policyName, String readTag) { // 设置ABAC读取标签
      checkNotNull(policyName); // 检查策略名称不为空
      checkNotNull(readTag); // 检查读取标签不为空
      AbacOperationAttributes.setReadTag(attributes, policyName, readTag); // 通过AbacOperationAttributes设置读取标签
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public Get build() { // 构建最终的Get对象
      return build(ImmutableSet.of()); // 调用带参数的build方法，条件集合为空
    }

    private Get build(ImmutableSet<Conjunction> conjunctions) { // 私有build方法，根据条件集合构建Get对象
      return new Get( // 创建Get实例
          namespaceName, // 命名空间名称
          tableName, // 表名
          partitionKey, // 分区键
          clusteringKey, // 聚类键
          consistency, // 一致性级别
          ImmutableMap.copyOf(attributes), // 属性的不可变副本
          projections, // 投影字段列表
          conjunctions); // 条件集合
    }
  }

  public static class BuildableGetWithPartitionKey extends BuildableGet // 内部类BuildableGetWithPartitionKey，支持分区键的Get构建器，支持Where条件
      implements OperationBuilder.Where<BuildableGetWithOngoingWhere>, // 实现Where接口，支持添加条件表达式
          WhereAnd<BuildableGetWithOngoingWhereAnd>, // 实现WhereAnd接口，支持添加AND条件
          WhereOr<BuildableGetWithOngoingWhereOr> { // 实现WhereOr接口，支持添加OR条件

    private BuildableGetWithPartitionKey( // 私有构造函数，初始化命名空间、表名和分区键
        @Nullable String namespace, String table, Key partitionKey) {
      super(namespace, table, partitionKey); // 调用父类构造函数设置基本参数
    }

    @Override
    public BuildableGetWithPartitionKey clusteringKey(Key clusteringKey) { // 设置聚类键
      super.clusteringKey(clusteringKey); // 调用父类方法设置聚类键
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetWithPartitionKey projection(String projection) { // 添加单个投影字段
      super.projection(projection); // 调用父类方法添加投影字段
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetWithPartitionKey projections(Collection<String> projections) { // 添加多个投影字段
      super.projections(projections); // 调用父类方法添加投影字段集合
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetWithPartitionKey projections(String... projections) { // 添加多个投影字段（可变参数）
      return projections(Arrays.asList(projections)); // 转换为列表后调用父类方法
    }

    @Override
    public BuildableGetWithPartitionKey consistency(com.scalar.db.api.Consistency consistency) { // 设置一致性级别
      super.consistency(consistency); // 调用父类方法设置一致性级别
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetWithPartitionKey attribute(String name, String value) { // 添加单个属性
      super.attribute(name, value); // 调用父类方法添加属性
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetWithPartitionKey attributes(Map<String, String> attributes) { // 添加多个属性
      super.attributes(attributes); // 调用父类方法添加属性映射
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGet readTag(String policyName, String readTag) { // 设置ABAC读取标签
      super.readTag(policyName, readTag); // 调用父类方法设置读取标签
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetWithOngoingWhere where(ConditionalExpression condition) { // 添加WHERE条件表达式
      checkNotNull(condition); // 检查条件不为空
      return new BuildableGetWithOngoingWhere(this, condition); // 创建并返回BuildableGetWithOngoingWhere对象
    }

    @Override
    public BuildableGetWithOngoingWhereAnd where(OrConditionSet orConditionSet) { // 添加WHERE条件的OR条件集
      checkNotNull(orConditionSet); // 检查OR条件集不为空
      return new BuildableGetWithOngoingWhereAnd(this, orConditionSet); // 创建并返回BuildableGetWithOngoingWhereAnd对象
    }

    @Override
    public BuildableGetWithOngoingWhereOr where(AndConditionSet andConditionSet) { // 添加WHERE条件的AND条件集
      checkNotNull(andConditionSet); // 检查AND条件集不为空
      return new BuildableGetWithOngoingWhereOr(this, andConditionSet); // 创建并返回BuildableGetWithOngoingWhereOr对象
    }

    @Override
    public BuildableGetWithOngoingWhereAnd whereAnd(Set<OrConditionSet> orConditionSets) { // 添加多个OR条件集（AND连接）
      checkNotNull(orConditionSets); // 检查OR条件集不为空
      return new BuildableGetWithOngoingWhereAnd(this, orConditionSets); // 创建并返回BuildableGetWithOngoingWhereAnd对象
    }

    @Override
    public BuildableGetWithOngoingWhereOr whereOr(Set<AndConditionSet> andConditionSets) { // 添加多个AND条件集（OR连接）
      checkNotNull(andConditionSets); // 检查AND条件集不为空
      return new BuildableGetWithOngoingWhereOr(this, andConditionSets); // 创建并返回BuildableGetWithOngoingWhereOr对象
    }
  }

  public static class BuildableGetWithOngoingWhere extends BuildableGetWithWhere // 内部类BuildableGetWithOngoingWhere，表示正在进行WHERE条件构建的Get对象
      implements And<BuildableGetWithOngoingWhereAnd>, Or<BuildableGetWithOngoingWhereOr> { // 实现And和Or接口，支持继续添加条件

    private BuildableGetWithOngoingWhere(BuildableGet buildable, ConditionalExpression condition) { // 私有构造函数，初始化构建器和初始条件
      super(buildable, condition); // 调用父类构造函数设置构建器和条件
    }

    @Override
    public BuildableGetWithOngoingWhereAnd and(ConditionalExpression condition) { // 添加AND条件表达式
      checkNotNull(condition); // 检查条件不为空
      where.and(condition); // 将条件添加到WHERE子句的AND条件中
      return new BuildableGetWithOngoingWhereAnd(this); // 创建并返回BuildableGetWithOngoingWhereAnd对象
    }

    @Override
    public BuildableGetWithOngoingWhereAnd and(OrConditionSet orConditionSet) { // 添加AND条件（OR条件集）
      checkNotNull(orConditionSet); // 检查OR条件集不为空
      where.and(orConditionSet); // 将OR条件集添加到WHERE子句的AND条件中
      return new BuildableGetWithOngoingWhereAnd(this); // 创建并返回BuildableGetWithOngoingWhereAnd对象
    }

    @Override
    public BuildableGetWithOngoingWhereOr or(ConditionalExpression condition) { // 添加OR条件表达式
      checkNotNull(condition); // 检查条件不为空
      where.or(condition); // 将条件添加到WHERE子句的OR条件中
      return new BuildableGetWithOngoingWhereOr(this); // 创建并返回BuildableGetWithOngoingWhereOr对象
    }

    @Override
    public BuildableGetWithOngoingWhereOr or(AndConditionSet andConditionSet) { // 添加OR条件（AND条件集）
      checkNotNull(andConditionSet); // 检查AND条件集不为空
      where.or(andConditionSet); // 将AND条件集添加到WHERE子句的OR条件中
      return new BuildableGetWithOngoingWhereOr(this); // 创建并返回BuildableGetWithOngoingWhereOr对象
    }
  }

  public static class BuildableGetWithOngoingWhereAnd extends BuildableGetWithWhere // 内部类BuildableGetWithOngoingWhereAnd，表示正在进行AND条件构建的Get对象
      implements And<BuildableGetWithOngoingWhereAnd> { // 实现And接口，支持继续添加AND条件

    private BuildableGetWithOngoingWhereAnd(BuildableGetWithOngoingWhere buildable) { // 私有构造函数，从BuildableGetWithOngoingWhere复制
      super(buildable); // 调用父类构造函数复制构建器
    }

    private BuildableGetWithOngoingWhereAnd(BuildableGet buildable, OrConditionSet orConditionSet) { // 私有构造函数，初始化构建器和OR条件集
      super(buildable); // 调用父类构造函数设置构建器
      where.and(orConditionSet); // 将OR条件集添加到WHERE子句的AND条件中
    }

    private BuildableGetWithOngoingWhereAnd( // 私有构造函数，初始化构建器和多个OR条件集
        BuildableGet buildable, Set<OrConditionSet> orConditionSets) {
      super(buildable); // 调用父类构造函数设置构建器
      where.and(orConditionSets); // 将所有OR条件集添加到WHERE子句的AND条件中
    }

    @Override
    public BuildableGetWithOngoingWhereAnd and(ConditionalExpression condition) { // 添加AND条件表达式
      checkNotNull(condition); // 检查条件不为空
      where.and(condition); // 将条件添加到WHERE子句的AND条件中
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetWithOngoingWhereAnd and(OrConditionSet orConditionSet) { // 添加AND条件（OR条件集）
      checkNotNull(orConditionSet); // 检查OR条件集不为空
      where.and(orConditionSet); // 将OR条件集添加到WHERE子句的AND条件中
      return this; // 返回当前对象以支持链式调用
    }
  }

  public static class BuildableGetWithOngoingWhereOr extends BuildableGetWithWhere // 内部类BuildableGetWithOngoingWhereOr，表示正在进行OR条件构建的Get对象
      implements Or<BuildableGetWithOngoingWhereOr> { // 实现Or接口，支持继续添加OR条件

    private BuildableGetWithOngoingWhereOr(BuildableGetWithOngoingWhere buildable) { // 私有构造函数，从BuildableGetWithOngoingWhere复制
      super(buildable); // 调用父类构造函数复制构建器
    }

    private BuildableGetWithOngoingWhereOr( // 私有构造函数，初始化构建器和AND条件集
        BuildableGet buildable, AndConditionSet andConditionSet) {
      super(buildable); // 调用父类构造函数设置构建器
      where.or(andConditionSet); // 将AND条件集添加到WHERE子句的OR条件中
    }

    private BuildableGetWithOngoingWhereOr( // 私有构造函数，初始化构建器和多个AND条件集
        BuildableGet buildable, Set<AndConditionSet> andConditionSets) {
      super(buildable); // 调用父类构造函数设置构建器
      where.or(andConditionSets); // 将所有AND条件集添加到WHERE子句的OR条件中
    }

    @Override
    public BuildableGetWithOngoingWhereOr or(ConditionalExpression condition) { // 添加OR条件表达式
      checkNotNull(condition); // 检查条件不为空
      where.or(condition); // 将条件添加到WHERE子句的OR条件中
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetWithOngoingWhereOr or(AndConditionSet andConditionSet) { // 添加OR条件（AND条件集）
      checkNotNull(andConditionSet); // 检查AND条件集不为空
      where.or(andConditionSet); // 将AND条件集添加到WHERE子句的OR条件中
      return this; // 返回当前对象以支持链式调用
    }
  }

  public static class BuildableGetWithWhere extends BuildableGet { // 内部类BuildableGetWithWhere，包含WHERE条件的Get构建器

    final SelectionBuilder.Where where; // WHERE条件对象，用于存储查询条件

    private BuildableGetWithWhere(BuildableGet buildable) { // 私有构造函数，从BuildableGet复制
      this(buildable, null); // 调用另一个构造函数，条件为null
    }

    private BuildableGetWithWhere( // 私有构造函数，初始化构建器和条件
        BuildableGet buildable, @Nullable ConditionalExpression condition) {
      super(buildable); // 调用父类构造函数复制构建器
      this.where = new SelectionBuilder.Where(condition); // 创建WHERE条件对象
    }

    private BuildableGetWithWhere(BuildableGetWithOngoingWhere buildable) { // 私有构造函数，从BuildableGetWithOngoingWhere复制
      super(buildable); // 调用父类构造函数复制构建器
      this.where = buildable.where; // 复制WHERE条件对象
    }

    @Override
    public Get build() { // 构建最终的Get对象
      return super.build(getConjunctions(where)); // 调用父类build方法，将WHERE条件转换为合取式
    }
  }

  public static class BuildableGetWithIndex // 内部类BuildableGetWithIndex，使用索引键的Get构建器，支持Where条件
      implements Consistency<BuildableGetWithIndex>, // 实现Consistency接口，支持设置一致性级别
          Projection<BuildableGetWithIndex>, // 实现Projection接口，支持设置投影字段
          Attribute<BuildableGetWithIndex>, // 实现Attribute接口，支持设置属性
          AbacReadTagAttribute<BuildableGetWithIndex>, // 实现AbacReadTagAttribute接口，支持设置ABAC读取标签
          OperationBuilder.Where<BuildableGetWithIndexOngoingWhere>, // 实现Where接口，支持添加条件表达式
          WhereAnd<BuildableGetWithIndexOngoingWhereAnd>, // 实现WhereAnd接口，支持添加AND条件
          WhereOr<BuildableGetWithIndexOngoingWhereOr> { // 实现WhereOr接口，支持添加OR条件
    @Nullable private final String namespaceName; // 命名空间名称，可为空
    private final String tableName; // 表名
    private final Key indexKey; // 索引键，用于通过索引查询记录
    private final List<String> projections = new ArrayList<>(); // 投影字段列表，用于指定要返回的列
    @Nullable private com.scalar.db.api.Consistency consistency; // 一致性级别，可为空
    private final Map<String, String> attributes = new HashMap<>(); // 属性映射，用于存储额外的操作属性

    private BuildableGetWithIndex(@Nullable String namespace, String table, Key indexKey) { // 私有构造函数，初始化命名空间、表名和索引键
      namespaceName = namespace; // 设置命名空间名称
      tableName = table; // 设置表名
      this.indexKey = indexKey; // 设置索引键
    }

    @Override
    public BuildableGetWithIndex projection(String projection) { // 添加单个投影字段
      checkNotNull(projection); // 检查投影字段不为空
      projections.add(projection); // 将投影字段添加到列表
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetWithIndex projections(Collection<String> projections) { // 添加多个投影字段
      checkNotNull(projections); // 检查投影集合不为空
      this.projections.addAll(projections); // 将所有投影字段添加到列表
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetWithIndex projections(String... projections) { // 添加多个投影字段（可变参数）
      return projections(Arrays.asList(projections)); // 转换为列表后调用projections方法
    }

    @Override
    public BuildableGetWithIndex consistency(com.scalar.db.api.Consistency consistency) { // 设置一致性级别
      checkNotNull(consistency); // 检查一致性级别不为空
      this.consistency = consistency; // 设置一致性级别
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetWithIndex attribute(String name, String value) { // 添加单个属性
      checkNotNull(name); // 检查属性名不为空
      checkNotNull(value); // 检查属性值不为空
      attributes.put(name, value); // 将属性添加到映射中
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetWithIndex attributes(Map<String, String> attributes) { // 添加多个属性
      checkNotNull(attributes); // 检查属性映射不为空
      this.attributes.putAll(attributes); // 将所有属性添加到映射中
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetWithIndex readTag(String policyName, String readTag) { // 设置ABAC读取标签
      checkNotNull(policyName); // 检查策略名称不为空
      checkNotNull(readTag); // 检查读取标签不为空
      AbacOperationAttributes.setReadTag(attributes, policyName, readTag); // 通过AbacOperationAttributes设置读取标签
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetWithIndexOngoingWhere where(ConditionalExpression condition) { // 添加WHERE条件表达式
      checkNotNull(condition); // 检查条件不为空
      return new BuildableGetWithIndexOngoingWhere(this, condition); // 创建并返回BuildableGetWithIndexOngoingWhere对象
    }

    @Override
    public BuildableGetWithIndexOngoingWhereAnd where(OrConditionSet orConditionSet) { // 添加WHERE条件的OR条件集
      checkNotNull(orConditionSet); // 检查OR条件集不为空
      return new BuildableGetWithIndexOngoingWhereAnd(this, orConditionSet); // 创建并返回BuildableGetWithIndexOngoingWhereAnd对象
    }

    @Override
    public BuildableGetWithIndexOngoingWhereOr where(AndConditionSet andConditionSet) { // 添加WHERE条件的AND条件集
      checkNotNull(andConditionSet); // 检查AND条件集不为空
      return new BuildableGetWithIndexOngoingWhereOr(this, andConditionSet); // 创建并返回BuildableGetWithIndexOngoingWhereOr对象
    }

    @Override
    public BuildableGetWithIndexOngoingWhereAnd whereAnd(Set<OrConditionSet> orConditionSets) { // 添加多个OR条件集（AND连接）
      checkNotNull(orConditionSets); // 检查OR条件集不为空
      return new BuildableGetWithIndexOngoingWhereAnd(this, orConditionSets); // 创建并返回BuildableGetWithIndexOngoingWhereAnd对象
    }

    @Override
    public BuildableGetWithIndexOngoingWhereOr whereOr(Set<AndConditionSet> andConditionSets) { // 添加多个AND条件集（OR连接）
      checkNotNull(andConditionSets); // 检查AND条件集不为空
      return new BuildableGetWithIndexOngoingWhereOr(this, andConditionSets); // 创建并返回BuildableGetWithIndexOngoingWhereOr对象
    }

    public Get build() { // 构建最终的Get对象
      return build(ImmutableSet.of()); // 调用带参数的build方法，条件集合为空
    }

    private Get build(ImmutableSet<Conjunction> conjunctions) { // 私有build方法，根据条件集合构建GetWithIndex对象
      return new GetWithIndex( // 创建GetWithIndex实例
          namespaceName, // 命名空间名称
          tableName, // 表名
          indexKey, // 索引键
          consistency, // 一致性级别
          ImmutableMap.copyOf(attributes), // 属性的不可变副本
          projections, // 投影字段列表
          conjunctions); // 条件集合
    }
  }

  public static class BuildableGetWithIndexOngoingWhere extends BuildableGetWithIndexWhere // 内部类BuildableGetWithIndexOngoingWhere，表示正在进行WHERE条件构建的GetWithIndex对象
      implements And<BuildableGetWithIndexOngoingWhereAnd>, // 实现And接口，支持继续添加AND条件
          Or<BuildableGetWithIndexOngoingWhereOr> { // 实现Or接口，支持继续添加OR条件

    private BuildableGetWithIndexOngoingWhere( // 私有构造函数，初始化构建器和初始条件
        BuildableGetWithIndex buildable, ConditionalExpression condition) {
      super(buildable, condition); // 调用父类构造函数设置构建器和条件
    }

    @Override
    public BuildableGetWithIndexOngoingWhereAnd and(ConditionalExpression condition) { // 添加AND条件表达式
      checkNotNull(condition); // 检查条件不为空
      where.and(condition); // 将条件添加到WHERE子句的AND条件中
      return new BuildableGetWithIndexOngoingWhereAnd(this); // 创建并返回BuildableGetWithIndexOngoingWhereAnd对象
    }

    @Override
    public BuildableGetWithIndexOngoingWhereAnd and(OrConditionSet orConditionSet) { // 添加AND条件（OR条件集）
      checkNotNull(orConditionSet); // 检查OR条件集不为空
      where.and(orConditionSet); // 将OR条件集添加到WHERE子句的AND条件中
      return new BuildableGetWithIndexOngoingWhereAnd(this); // 创建并返回BuildableGetWithIndexOngoingWhereAnd对象
    }

    @Override
    public BuildableGetWithIndexOngoingWhereOr or(ConditionalExpression condition) { // 添加OR条件表达式
      checkNotNull(condition); // 检查条件不为空
      where.or(condition); // 将条件添加到WHERE子句的OR条件中
      return new BuildableGetWithIndexOngoingWhereOr(this); // 创建并返回BuildableGetWithIndexOngoingWhereOr对象
    }

    @Override
    public BuildableGetWithIndexOngoingWhereOr or(AndConditionSet andConditionSet) { // 添加OR条件（AND条件集）
      checkNotNull(andConditionSet); // 检查AND条件集不为空
      where.or(andConditionSet); // 将AND条件集添加到WHERE子句的OR条件中
      return new BuildableGetWithIndexOngoingWhereOr(this); // 创建并返回BuildableGetWithIndexOngoingWhereOr对象
    }
  }

  public static class BuildableGetWithIndexOngoingWhereAnd extends BuildableGetWithIndexWhere // 内部类BuildableGetWithIndexOngoingWhereAnd，表示正在进行AND条件构建的GetWithIndex对象
      implements And<BuildableGetWithIndexOngoingWhereAnd> { // 实现And接口，支持继续添加AND条件

    private BuildableGetWithIndexOngoingWhereAnd(BuildableGetWithIndexOngoingWhere buildable) { // 私有构造函数，从BuildableGetWithIndexOngoingWhere复制
      super(buildable); // 调用父类构造函数复制构建器
    }

    private BuildableGetWithIndexOngoingWhereAnd( // 私有构造函数，初始化构建器和OR条件集
        BuildableGetWithIndex buildable, OrConditionSet orConditionSet) {
      super(buildable); // 调用父类构造函数设置构建器
      where.and(orConditionSet); // 将OR条件集添加到WHERE子句的AND条件中
    }

    private BuildableGetWithIndexOngoingWhereAnd( // 私有构造函数，初始化构建器和多个OR条件集
        BuildableGetWithIndex buildable, Set<OrConditionSet> orConditionSets) {
      super(buildable); // 调用父类构造函数设置构建器
      where.and(orConditionSets); // 将所有OR条件集添加到WHERE子句的AND条件中
    }

    @Override
    public BuildableGetWithIndexOngoingWhereAnd and(ConditionalExpression condition) { // 添加AND条件表达式
      checkNotNull(condition); // 检查条件不为空
      where.and(condition); // 将条件添加到WHERE子句的AND条件中
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetWithIndexOngoingWhereAnd and(OrConditionSet orConditionSet) { // 添加AND条件（OR条件集）
      checkNotNull(orConditionSet); // 检查OR条件集不为空
      where.and(orConditionSet); // 将OR条件集添加到WHERE子句的AND条件中
      return this; // 返回当前对象以支持链式调用
    }
  }

  public static class BuildableGetWithIndexOngoingWhereOr extends BuildableGetWithIndexWhere // 内部类BuildableGetWithIndexOngoingWhereOr，表示正在进行OR条件构建的GetWithIndex对象
      implements Or<BuildableGetWithIndexOngoingWhereOr> { // 实现Or接口，支持继续添加OR条件

    private BuildableGetWithIndexOngoingWhereOr(BuildableGetWithIndexOngoingWhere buildable) { // 私有构造函数，从BuildableGetWithIndexOngoingWhere复制
      super(buildable); // 调用父类构造函数复制构建器
    }

    private BuildableGetWithIndexOngoingWhereOr( // 私有构造函数，初始化构建器和AND条件集
        BuildableGetWithIndex buildable, AndConditionSet andConditionSet) {
      super(buildable); // 调用父类构造函数设置构建器
      where.or(andConditionSet); // 将AND条件集添加到WHERE子句的OR条件中
    }

    private BuildableGetWithIndexOngoingWhereOr( // 私有构造函数，初始化构建器和多个AND条件集
        BuildableGetWithIndex buildable, Set<AndConditionSet> andConditionSets) {
      super(buildable); // 调用父类构造函数设置构建器
      where.or(andConditionSets); // 将所有AND条件集添加到WHERE子句的OR条件中
    }

    @Override
    public BuildableGetWithIndexOngoingWhereOr or(ConditionalExpression condition) { // 添加OR条件表达式
      checkNotNull(condition); // 检查条件不为空
      where.or(condition); // 将条件添加到WHERE子句的OR条件中
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetWithIndexOngoingWhereOr or(AndConditionSet andConditionSet) { // 添加OR条件（AND条件集）
      checkNotNull(andConditionSet); // 检查AND条件集不为空
      where.or(andConditionSet); // 将AND条件集添加到WHERE子句的OR条件中
      return this; // 返回当前对象以支持链式调用
    }
  }

  public static class BuildableGetWithIndexWhere // 内部类BuildableGetWithIndexWhere，包含WHERE条件的GetWithIndex构建器
      implements Consistency<BuildableGetWithIndexWhere>, // 实现Consistency接口，支持设置一致性级别
          Projection<BuildableGetWithIndexWhere>, // 实现Projection接口，支持设置投影字段
          Attribute<BuildableGetWithIndexWhere>, // 实现Attribute接口，支持设置属性
          AbacReadTagAttribute<BuildableGetWithIndexWhere> { // 实现AbacReadTagAttribute接口，支持设置ABAC读取标签

    BuildableGetWithIndex buildableGetWithIndex; // BuildableGetWithIndex对象，用于构建GetWithIndex
    final SelectionBuilder.Where where; // WHERE条件对象，用于存储查询条件

    private BuildableGetWithIndexWhere(BuildableGetWithIndex buildable) { // 私有构造函数，从BuildableGetWithIndex复制
      this(buildable, null); // 调用另一个构造函数，条件为null
    }

    private BuildableGetWithIndexWhere( // 私有构造函数，初始化构建器和条件
        BuildableGetWithIndex buildable, @Nullable ConditionalExpression condition) {
      this.buildableGetWithIndex = buildable; // 设置BuildableGetWithIndex对象
      this.where = new SelectionBuilder.Where(condition); // 创建WHERE条件对象
    }

    private BuildableGetWithIndexWhere(BuildableGetWithIndexOngoingWhere buildable) { // 私有构造函数，从BuildableGetWithIndexOngoingWhere复制
      this.buildableGetWithIndex = buildable.buildableGetWithIndex; // 复制BuildableGetWithIndex对象
      this.where = buildable.where; // 复制WHERE条件对象
    }

    @Override
    public BuildableGetWithIndexWhere projection(String projection) { // 添加单个投影字段
      buildableGetWithIndex = buildableGetWithIndex.projections(projection); // 调用BuildableGetWithIndex的projections方法
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetWithIndexWhere projections(Collection<String> projections) { // 添加多个投影字段
      buildableGetWithIndex = buildableGetWithIndex.projections(projections); // 调用BuildableGetWithIndex的projections方法
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetWithIndexWhere projections(String... projections) { // 添加多个投影字段（可变参数）
      return projections(Arrays.asList(projections)); // 转换为列表后调用projections方法
    }

    @Override
    public BuildableGetWithIndexWhere consistency(com.scalar.db.api.Consistency consistency) { // 设置一致性级别
      buildableGetWithIndex = buildableGetWithIndex.consistency(consistency); // 调用BuildableGetWithIndex的consistency方法
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetWithIndexWhere attribute(String name, String value) { // 添加单个属性
      buildableGetWithIndex = buildableGetWithIndex.attribute(name, value); // 调用BuildableGetWithIndex的attribute方法
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetWithIndexWhere attributes(Map<String, String> attributes) { // 添加多个属性
      buildableGetWithIndex = buildableGetWithIndex.attributes(attributes); // 调用BuildableGetWithIndex的attributes方法
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetWithIndexWhere readTag(String policyName, String readTag) { // 设置ABAC读取标签
      buildableGetWithIndex = buildableGetWithIndex.readTag(policyName, readTag); // 调用BuildableGetWithIndex的readTag方法
      return this; // 返回当前对象以支持链式调用
    }

    public Get build() { // 构建最终的Get对象
      return buildableGetWithIndex.build(getConjunctions(where)); // 调用BuildableGetWithIndex的build方法，将WHERE条件转换为合取式
    }
  }

  public static class BuildableGetOrGetWithIndexFromExisting extends BuildableGet // 内部类BuildableGetOrGetWithIndexFromExisting，从现有Get对象创建构建器，支持修改和重新构建
      implements OperationBuilder.Namespace<BuildableGetOrGetWithIndexFromExisting>, // 实现Namespace接口，支持修改命名空间
          OperationBuilder.Table<BuildableGetOrGetWithIndexFromExisting>, // 实现Table接口，支持修改表名
          PartitionKey<BuildableGetOrGetWithIndexFromExisting>, // 实现PartitionKey接口，支持修改分区键
          IndexKey<BuildableGetOrGetWithIndexFromExisting>, // 实现IndexKey接口，支持修改索引键
          OperationBuilder.Where<BuildableGetFromExistingWithOngoingWhere>, // 实现Where接口，支持添加条件表达式
          WhereAnd<BuildableGetFromExistingWithOngoingWhereAnd>, // 实现WhereAnd接口，支持添加AND条件
          WhereOr<BuildableGetFromExistingWithOngoingWhereOr>, // 实现WhereOr接口，支持添加OR条件
          ClearConditions<BuildableGetOrGetWithIndexFromExisting>, // 实现ClearConditions接口，支持清除条件
          ClearProjections<BuildableGetOrGetWithIndexFromExisting>, // 实现ClearProjections接口，支持清除投影字段
          ClearClusteringKey<BuildableGetOrGetWithIndexFromExisting>, // 实现ClearClusteringKey接口，支持清除聚类键
          ClearNamespace<BuildableGetOrGetWithIndexFromExisting>, // 实现ClearNamespace接口，支持清除命名空间
          ClearAttribute<BuildableGetOrGetWithIndexFromExisting>, // 实现ClearAttribute接口，支持清除属性
          ClearAbacReadTagAttribute<BuildableGetOrGetWithIndexFromExisting> { // 实现ClearAbacReadTagAttribute接口，支持清除ABAC读取标签

    private Key indexKey; // 索引键，用于GetWithIndex操作
    private final boolean isGetWithIndex; // 标识是否为GetWithIndex操作
    final Set<Set<ConditionalExpression>> conjunctions = new HashSet<>(); // 条件合取式集合，存储WHERE条件

    BuildableGetOrGetWithIndexFromExisting(Get get) { // 构造函数，从现有Get对象创建构建器
      super(get.forNamespace().orElse(null), get.forTable().orElse(null), get.getPartitionKey()); // 调用父类构造函数，从Get对象获取命名空间、表名和分区键
      clusteringKey = get.getClusteringKey().orElse(null); // 从Get对象获取聚类键
      projections.addAll(get.getProjections()); // 从Get对象添加所有投影字段
      consistency = get.getConsistency(); // 从Get对象获取一致性级别
      attributes.putAll(get.getAttributes()); // 从Get对象添加所有属性
      isGetWithIndex = get instanceof GetWithIndex; // 判断是否为GetWithIndex类型
      if (isGetWithIndex) { // 如果是GetWithIndex
        indexKey = get.getPartitionKey(); // 将分区键作为索引键（GetWithIndex中partitionKey存储的是indexKey）
      }
      conjunctions.addAll( // 添加所有条件合取式
          get.getConjunctions().stream() // 获取Get对象的所有合取式
              .map(Conjunction::getConditions) // 将每个合取式转换为条件集合
              .collect(Collectors.toSet())); // 收集为Set
    }

    @Override
    public BuildableGetOrGetWithIndexFromExisting namespace(String namespaceName) { // 设置命名空间名称
      checkNotNull(namespaceName); // 检查命名空间名称不为空
      this.namespaceName = namespaceName; // 设置命名空间名称
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetOrGetWithIndexFromExisting table(String tableName) { // 设置表名
      checkNotNull(tableName); // 检查表名不为空
      this.tableName = tableName; // 设置表名
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetOrGetWithIndexFromExisting partitionKey(Key partitionKey) { // 设置分区键
      checkNotGetWithIndex(); // 检查不是GetWithIndex操作
      checkNotNull(partitionKey); // 检查分区键不为空
      this.partitionKey = partitionKey; // 设置分区键
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetOrGetWithIndexFromExisting indexKey(Key indexKey) { // 设置索引键
      checkNotGet(); // 检查是GetWithIndex操作
      checkNotNull(indexKey); // 检查索引键不为空
      this.indexKey = indexKey; // 设置索引键
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetOrGetWithIndexFromExisting clusteringKey(Key clusteringKey) { // 设置聚类键
      checkNotGetWithIndex(); // 检查不是GetWithIndex操作
      super.clusteringKey(clusteringKey); // 调用父类方法设置聚类键
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetOrGetWithIndexFromExisting consistency( // 设置一致性级别
        com.scalar.db.api.Consistency consistency) {
      super.consistency(consistency); // 调用父类方法设置一致性级别
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetOrGetWithIndexFromExisting projection(String projection) { // 添加单个投影字段
      super.projection(projection); // 调用父类方法添加投影字段
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetOrGetWithIndexFromExisting projections(Collection<String> projections) { // 添加多个投影字段
      super.projections(projections); // 调用父类方法添加投影字段集合
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetOrGetWithIndexFromExisting projections(String... projections) { // 添加多个投影字段（可变参数）
      super.projections(projections); // 调用父类方法添加投影字段
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetOrGetWithIndexFromExisting attribute(String name, String value) { // 添加单个属性
      super.attribute(name, value); // 调用父类方法添加属性
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetOrGetWithIndexFromExisting attributes(Map<String, String> attributes) { // 添加多个属性
      super.attributes(attributes); // 调用父类方法添加属性映射
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGet readTag(String policyName, String readTag) { // 设置ABAC读取标签
      super.readTag(policyName, readTag); // 调用父类方法设置读取标签
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetFromExistingWithOngoingWhere where(ConditionalExpression condition) { // 添加WHERE条件表达式
      checkConditionsEmpty(); // 检查条件集合为空
      checkNotNull(condition); // 检查条件不为空
      return new BuildableGetFromExistingWithOngoingWhere(this, condition); // 创建并返回BuildableGetFromExistingWithOngoingWhere对象
    }

    @Override
    public BuildableGetFromExistingWithOngoingWhereAnd where(OrConditionSet orConditionSet) { // 添加WHERE条件的OR条件集
      checkConditionsEmpty(); // 检查条件集合为空
      checkNotNull(orConditionSet); // 检查OR条件集不为空
      return new BuildableGetFromExistingWithOngoingWhereAnd(this, orConditionSet); // 创建并返回BuildableGetFromExistingWithOngoingWhereAnd对象
    }

    @Override
    public BuildableGetFromExistingWithOngoingWhereOr where(AndConditionSet andConditionSet) { // 添加WHERE条件的AND条件集
      checkConditionsEmpty(); // 检查条件集合为空
      checkNotNull(andConditionSet); // 检查AND条件集不为空
      return new BuildableGetFromExistingWithOngoingWhereOr(this, andConditionSet); // 创建并返回BuildableGetFromExistingWithOngoingWhereOr对象
    }

    @Override
    public BuildableGetFromExistingWithOngoingWhereAnd whereAnd( // 添加多个OR条件集（AND连接）
        Set<OrConditionSet> orConditionSets) {
      checkConditionsEmpty(); // 检查条件集合为空
      checkNotNull(orConditionSets); // 检查OR条件集不为空
      return new BuildableGetFromExistingWithOngoingWhereAnd(this, orConditionSets); // 创建并返回BuildableGetFromExistingWithOngoingWhereAnd对象
    }

    @Override
    public BuildableGetFromExistingWithOngoingWhereOr whereOr( // 添加多个AND条件集（OR连接）
        Set<AndConditionSet> andConditionSets) {
      checkConditionsEmpty(); // 检查条件集合为空
      checkNotNull(andConditionSets); // 检查AND条件集不为空
      return new BuildableGetFromExistingWithOngoingWhereOr(this, andConditionSets); // 创建并返回BuildableGetFromExistingWithOngoingWhereOr对象
    }

    @Override
    public BuildableGetOrGetWithIndexFromExisting clearProjections() { // 清除所有投影字段
      this.projections.clear(); // 清空投影字段列表
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetOrGetWithIndexFromExisting clearClusteringKey() { // 清除聚类键
      checkNotGetWithIndex(); // 检查不是GetWithIndex操作
      this.clusteringKey = null; // 将聚类键设置为null
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetOrGetWithIndexFromExisting clearConditions() { // 清除所有条件
      this.conjunctions.clear(); // 清空条件合取式集合
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetOrGetWithIndexFromExisting clearNamespace() { // 清除命名空间
      this.namespaceName = null; // 将命名空间名称设置为null
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetOrGetWithIndexFromExisting clearAttributes() { // 清除所有属性
      this.attributes.clear(); // 清空属性映射
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetOrGetWithIndexFromExisting clearAttribute(String name) { // 清除指定属性
      checkNotNull(name); // 检查属性名不为空
      this.attributes.remove(name); // 从属性映射中移除指定属性
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetOrGetWithIndexFromExisting clearReadTag(String policyName) { // 清除指定策略的ABAC读取标签
      AbacOperationAttributes.clearReadTag(attributes, policyName); // 通过AbacOperationAttributes清除读取标签
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetOrGetWithIndexFromExisting clearReadTags() { // 清除所有ABAC读取标签
      AbacOperationAttributes.clearReadTags(attributes); // 通过AbacOperationAttributes清除所有读取标签
      return this; // 返回当前对象以支持链式调用
    }

    private void checkNotGet() { // 检查是否为GetWithIndex操作

          if (!isGetWithIndex) { // 如果不是GetWithIndex操作

            throw new UnsupportedOperationException( // 抛出不支持操作异常

                CoreError

                    .GET_BUILD_ERROR_OPERATION_NOT_SUPPORTED_WHEN_GETTING_RECORDS_OF_DATABASE_WITHOUT_USING_INDEX // 错误信息：在不使用索引获取数据库记录时不支持此操作

                    .buildMessage()); // 构建错误消息

          }

        }

    

        private void checkNotGetWithIndex() { // 检查是否不是GetWithIndex操作

          if (isGetWithIndex) { // 如果是GetWithIndex操作

            throw new UnsupportedOperationException( // 抛出不支持操作异常

                CoreError

                    .GET_BUILD_ERROR_OPERATION_NOT_SUPPORTED_WHEN_GETTING_RECORDS_OF_DATABASE_USING_INDEX // 错误信息：在使用索引获取数据库记录时不支持此操作

                    .buildMessage()); // 构建错误消息

          }

        }

    

        private void checkConditionsEmpty() { // 检查条件集合是否为空

          if (!conjunctions.isEmpty()) { // 如果条件集合不为空

            throw new IllegalStateException( // 抛出非法状态异常

                CoreError.GET_BUILD_ERROR_OPERATION_SUPPORTED_ONLY_WHEN_NO_CONDITIONS_ARE_SPECIFIED // 错误信息：此操作仅在未指定条件时支持

                    .buildMessage()); // 构建错误消息

          }

        }

    

        @Override

        public Get build() { // 构建最终的Get对象

          return build( // 调用带参数的build方法

              conjunctions.stream() // 将条件合取式集合转换为流

                  .map(Conjunction::of) // 将每个条件集合转换为Conjunction对象

                  .collect(ImmutableSet.toImmutableSet())); // 收集为不可变的Conjunction集合

        }

    

        private Get build(ImmutableSet<Conjunction> conjunctions) { // 私有build方法，根据条件集合构建Get对象

          if (isGetWithIndex) { // 如果是GetWithIndex操作

            return new GetWithIndex( // 创建GetWithIndex实例

                namespaceName, // 命名空间名称

                tableName, // 表名

                indexKey, // 索引键

                consistency, // 一致性级别

                ImmutableMap.copyOf(attributes), // 属性的不可变副本

                projections, // 投影字段列表

                conjunctions); // 条件集合

          } else { // 如果是普通Get操作

    

            return new Get( // 创建Get实例

                namespaceName, // 命名空间名称

                tableName, // 表名

                partitionKey, // 分区键

                clusteringKey, // 聚类键

                consistency, // 一致性级别

                ImmutableMap.copyOf(attributes), // 属性的不可变副本

                projections, // 投影字段列表

                conjunctions); // 条件集合

          }

        }

      }

  public static class BuildableGetFromExistingWithWhere // 内部类BuildableGetFromExistingWithWhere，从现有Get对象创建的包含WHERE条件的构建器
      implements OperationBuilder.Namespace<BuildableGetFromExistingWithWhere>, // 实现Namespace接口，支持修改命名空间
          OperationBuilder.Table<BuildableGetFromExistingWithWhere>, // 实现Table接口，支持修改表名
          PartitionKey<BuildableGetFromExistingWithWhere>, // 实现PartitionKey接口，支持修改分区键
          ClusteringKey<BuildableGetFromExistingWithWhere>, // 实现ClusteringKey接口，支持修改聚类键
          IndexKey<BuildableGetFromExistingWithWhere>, // 实现IndexKey接口，支持修改索引键
          Consistency<BuildableGetFromExistingWithWhere>, // 实现Consistency接口，支持设置一致性级别
          Projection<BuildableGetFromExistingWithWhere>, // 实现Projection接口，支持设置投影字段
          Attribute<BuildableGetFromExistingWithWhere>, // 实现Attribute接口，支持设置属性
          AbacReadTagAttribute<BuildableGetFromExistingWithWhere>, // 实现AbacReadTagAttribute接口，支持设置ABAC读取标签
          ClearProjections<BuildableGetFromExistingWithWhere>, // 实现ClearProjections接口，支持清除投影字段
          ClearNamespace<BuildableGetFromExistingWithWhere>, // 实现ClearNamespace接口，支持清除命名空间
          ClearAttribute<BuildableGetFromExistingWithWhere>, // 实现ClearAttribute接口，支持清除属性
          ClearAbacReadTagAttribute<BuildableGetFromExistingWithWhere> { // 实现ClearAbacReadTagAttribute接口，支持清除ABAC读取标签

    private final BuildableGetOrGetWithIndexFromExisting BuildableGetFromExisting; // BuildableGetOrGetWithIndexFromExisting对象，用于构建Get或GetWithIndex
    final SelectionBuilder.Where where; // WHERE条件对象，用于存储查询条件

    private BuildableGetFromExistingWithWhere(BuildableGetFromExistingWithWhere buildable) { // 私有构造函数，从BuildableGetFromExistingWithWhere复制
      this.BuildableGetFromExisting = buildable.BuildableGetFromExisting; // 复制BuildableGetOrGetWithIndexFromExisting对象
      this.where = buildable.where; // 复制WHERE条件对象
    }

    private BuildableGetFromExistingWithWhere( // 私有构造函数，初始化构建器和条件
        BuildableGetOrGetWithIndexFromExisting buildable,
        @Nullable ConditionalExpression condition) {
      this.BuildableGetFromExisting = buildable; // 设置BuildableGetOrGetWithIndexFromExisting对象
      this.where = new SelectionBuilder.Where(condition); // 创建WHERE条件对象
    }

    private BuildableGetFromExistingWithWhere(BuildableGetOrGetWithIndexFromExisting buildable) { // 私有构造函数，从BuildableGetOrGetWithIndexFromExisting复制
      this(buildable, null); // 调用另一个构造函数，条件为null
    }

    @Override
    public BuildableGetFromExistingWithWhere namespace(String namespaceName) { // 设置命名空间名称
      BuildableGetFromExisting.namespace(namespaceName); // 调用BuildableGetOrGetWithIndexFromExisting的namespace方法
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetFromExistingWithWhere table(String tableName) { // 设置表名
      BuildableGetFromExisting.table(tableName); // 调用BuildableGetOrGetWithIndexFromExisting的table方法
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetFromExistingWithWhere partitionKey(Key partitionKey) { // 设置分区键
      BuildableGetFromExisting.partitionKey(partitionKey); // 调用BuildableGetOrGetWithIndexFromExisting的partitionKey方法
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetFromExistingWithWhere clusteringKey(Key clusteringKey) { // 设置聚类键
      BuildableGetFromExisting.clusteringKey(clusteringKey); // 调用BuildableGetOrGetWithIndexFromExisting的clusteringKey方法
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetFromExistingWithWhere indexKey(Key indexKey) { // 设置索引键
      BuildableGetFromExisting.indexKey(indexKey); // 调用BuildableGetOrGetWithIndexFromExisting的indexKey方法
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetFromExistingWithWhere projection(String projection) { // 添加单个投影字段
      BuildableGetFromExisting.projections(projection); // 调用BuildableGetOrGetWithIndexFromExisting的projections方法
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetFromExistingWithWhere projections(Collection<String> projections) { // 添加多个投影字段
      BuildableGetFromExisting.projections(projections); // 调用BuildableGetOrGetWithIndexFromExisting的projections方法
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetFromExistingWithWhere projections(String... projections) { // 添加多个投影字段（可变参数）
      return projections(Arrays.asList(projections)); // 转换为列表后调用projections方法
    }

    @Override
    public BuildableGetFromExistingWithWhere consistency( // 设置一致性级别
        com.scalar.db.api.Consistency consistency) {
      BuildableGetFromExisting.consistency(consistency); // 调用BuildableGetOrGetWithIndexFromExisting的consistency方法
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetFromExistingWithWhere attribute(String name, String value) { // 添加单个属性
      BuildableGetFromExisting.attribute(name, value); // 调用BuildableGetOrGetWithIndexFromExisting的attribute方法
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetFromExistingWithWhere attributes(Map<String, String> attributes) { // 添加多个属性
      BuildableGetFromExisting.attributes(attributes); // 调用BuildableGetOrGetWithIndexFromExisting的attributes方法
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetFromExistingWithWhere readTag(String policyName, String readTag) { // 设置ABAC读取标签
      BuildableGetFromExisting.readTag(policyName, readTag); // 调用BuildableGetOrGetWithIndexFromExisting的readTag方法
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetFromExistingWithWhere clearProjections() { // 清除所有投影字段
      BuildableGetFromExisting.clearProjections(); // 调用BuildableGetOrGetWithIndexFromExisting的clearProjections方法
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetFromExistingWithWhere clearNamespace() { // 清除命名空间
      BuildableGetFromExisting.clearNamespace(); // 调用BuildableGetOrGetWithIndexFromExisting的clearNamespace方法
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetFromExistingWithWhere clearAttributes() { // 清除所有属性
      BuildableGetFromExisting.clearAttributes(); // 调用BuildableGetOrGetWithIndexFromExisting的clearAttributes方法
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetFromExistingWithWhere clearAttribute(String name) { // 清除指定属性
      BuildableGetFromExisting.clearAttribute(name); // 调用BuildableGetOrGetWithIndexFromExisting的clearAttribute方法
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetFromExistingWithWhere clearReadTag(String policyName) { // 清除指定策略的ABAC读取标签
      BuildableGetFromExisting.clearReadTag(policyName); // 调用BuildableGetOrGetWithIndexFromExisting的clearReadTag方法
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetFromExistingWithWhere clearReadTags() { // 清除所有ABAC读取标签
      BuildableGetFromExisting.clearReadTags(); // 调用BuildableGetOrGetWithIndexFromExisting的clearReadTags方法
      return this; // 返回当前对象以支持链式调用
    }

    public Get build() { // 构建最终的Get对象
      return BuildableGetFromExisting.build(getConjunctions(where)); // 调用BuildableGetOrGetWithIndexFromExisting的build方法，将WHERE条件转换为合取式
    }
  }

  public static class BuildableGetFromExistingWithOngoingWhere // 内部类BuildableGetFromExistingWithOngoingWhere，表示正在进行WHERE条件构建的GetFromExisting对象
      extends BuildableGetFromExistingWithWhere // 继承BuildableGetFromExistingWithWhere
      implements And<BuildableGetFromExistingWithOngoingWhereAnd>, // 实现And接口，支持继续添加AND条件
          Or<BuildableGetFromExistingWithOngoingWhereOr> { // 实现Or接口，支持继续添加OR条件

    private BuildableGetFromExistingWithOngoingWhere( // 私有构造函数，初始化构建器和初始条件
        BuildableGetOrGetWithIndexFromExisting buildable, ConditionalExpression condition) {
      super(buildable, condition); // 调用父类构造函数设置构建器和条件
    }

    @Override
    public BuildableGetFromExistingWithOngoingWhereAnd and(ConditionalExpression condition) { // 添加AND条件表达式
      checkNotNull(condition); // 检查条件不为空
      where.and(condition); // 将条件添加到WHERE子句的AND条件中
      return new BuildableGetFromExistingWithOngoingWhereAnd(this); // 创建并返回BuildableGetFromExistingWithOngoingWhereAnd对象
    }

    @Override
    public BuildableGetFromExistingWithOngoingWhereAnd and(OrConditionSet orConditionSet) { // 添加AND条件（OR条件集）
      checkNotNull(orConditionSet); // 检查OR条件集不为空
      where.and(orConditionSet); // 将OR条件集添加到WHERE子句的AND条件中
      return new BuildableGetFromExistingWithOngoingWhereAnd(this); // 创建并返回BuildableGetFromExistingWithOngoingWhereAnd对象
    }

    @Override
    public BuildableGetFromExistingWithOngoingWhereOr or(ConditionalExpression condition) { // 添加OR条件表达式
      checkNotNull(condition); // 检查条件不为空
      where.or(condition); // 将条件添加到WHERE子句的OR条件中
      return new BuildableGetFromExistingWithOngoingWhereOr(this); // 创建并返回BuildableGetFromExistingWithOngoingWhereOr对象
    }

    @Override
    public BuildableGetFromExistingWithOngoingWhereOr or(AndConditionSet andConditionSet) { // 添加OR条件（AND条件集）
      checkNotNull(andConditionSet); // 检查AND条件集不为空
      where.or(andConditionSet); // 将AND条件集添加到WHERE子句的OR条件中
      return new BuildableGetFromExistingWithOngoingWhereOr(this); // 创建并返回BuildableGetFromExistingWithOngoingWhereOr对象
    }
  }

  public static class BuildableGetFromExistingWithOngoingWhereOr // 内部类BuildableGetFromExistingWithOngoingWhereOr，表示正在进行OR条件构建的GetFromExisting对象
      extends BuildableGetFromExistingWithWhere // 继承BuildableGetFromExistingWithWhere
      implements Or<BuildableGetFromExistingWithOngoingWhereOr> { // 实现Or接口，支持继续添加OR条件

    private BuildableGetFromExistingWithOngoingWhereOr( // 私有构造函数，从BuildableGetFromExistingWithOngoingWhere复制
        BuildableGetFromExistingWithOngoingWhere buildable) {
      super(buildable); // 调用父类构造函数复制构建器
    }

    private BuildableGetFromExistingWithOngoingWhereOr( // 私有构造函数，初始化构建器和AND条件集
        BuildableGetOrGetWithIndexFromExisting buildable, AndConditionSet andConditionSet) {
      super(buildable); // 调用父类构造函数设置构建器
      where.or(andConditionSet); // 将AND条件集添加到WHERE子句的OR条件中
    }

    private BuildableGetFromExistingWithOngoingWhereOr( // 私有构造函数，初始化构建器和多个AND条件集
        BuildableGetOrGetWithIndexFromExisting buildable, Set<AndConditionSet> andConditionSets) {
      super(buildable); // 调用父类构造函数设置构建器
      where.or(andConditionSets); // 将所有AND条件集添加到WHERE子句的OR条件中
    }

    @Override
    public BuildableGetFromExistingWithOngoingWhereOr or(ConditionalExpression condition) { // 添加OR条件表达式
      checkNotNull(condition); // 检查条件不为空
      where.or(condition); // 将条件添加到WHERE子句的OR条件中
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetFromExistingWithOngoingWhereOr or(AndConditionSet andConditionSet) { // 添加OR条件（AND条件集）
      checkNotNull(andConditionSet); // 检查AND条件集不为空
      where.or(andConditionSet); // 将AND条件集添加到WHERE子句的OR条件中
      return this; // 返回当前对象以支持链式调用
    }
  }

  public static class BuildableGetFromExistingWithOngoingWhereAnd // 内部类BuildableGetFromExistingWithOngoingWhereAnd，表示正在进行AND条件构建的GetFromExisting对象
      extends BuildableGetFromExistingWithWhere // 继承BuildableGetFromExistingWithWhere
      implements And<BuildableGetFromExistingWithOngoingWhereAnd> { // 实现And接口，支持继续添加AND条件

    private BuildableGetFromExistingWithOngoingWhereAnd( // 私有构造函数，从BuildableGetFromExistingWithOngoingWhere复制
        BuildableGetFromExistingWithOngoingWhere buildable) {
      super(buildable); // 调用父类构造函数复制构建器
    }

    private BuildableGetFromExistingWithOngoingWhereAnd( // 私有构造函数，初始化构建器和OR条件集
        BuildableGetOrGetWithIndexFromExisting buildable, OrConditionSet orConditionSet) {
      super(buildable); // 调用父类构造函数设置构建器
      where.and(orConditionSet); // 将OR条件集添加到WHERE子句的AND条件中
    }

    private BuildableGetFromExistingWithOngoingWhereAnd( // 私有构造函数，初始化构建器和多个OR条件集
        BuildableGetOrGetWithIndexFromExisting buildable, Set<OrConditionSet> orConditionSets) {
      super(buildable); // 调用父类构造函数设置构建器
      where.and(orConditionSets); // 将所有OR条件集添加到WHERE子句的AND条件中
    }

    @Override
    public BuildableGetFromExistingWithOngoingWhereAnd and(ConditionalExpression condition) { // 添加AND条件表达式
      checkNotNull(condition); // 检查条件不为空
      where.and(condition); // 将条件添加到WHERE子句的AND条件中
      return this; // 返回当前对象以支持链式调用
    }

    @Override
    public BuildableGetFromExistingWithOngoingWhereAnd and(OrConditionSet orConditionSet) { // 添加AND条件（OR条件集）
      checkNotNull(orConditionSet); // 检查OR条件集不为空
      where.and(orConditionSet); // 将OR条件集添加到WHERE子句的AND条件中
      return this; // 返回当前对象以支持链式调用
    }
  }
}
