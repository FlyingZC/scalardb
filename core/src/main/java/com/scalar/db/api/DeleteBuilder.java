package com.scalar.db.api;

import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.collect.ImmutableMap;
import com.scalar.db.api.OperationBuilder.AbacReadTagAttribute;
import com.scalar.db.api.OperationBuilder.AbacWriteTagAttribute;
import com.scalar.db.api.OperationBuilder.Attribute;
import com.scalar.db.api.OperationBuilder.ClearAbacReadTagAttribute;
import com.scalar.db.api.OperationBuilder.ClearAbacWriteTagAttribute;
import com.scalar.db.api.OperationBuilder.ClearAttribute;
import com.scalar.db.api.OperationBuilder.ClearClusteringKey;
import com.scalar.db.api.OperationBuilder.ClearCondition;
import com.scalar.db.api.OperationBuilder.ClearNamespace;
import com.scalar.db.api.OperationBuilder.ClusteringKey;
import com.scalar.db.api.OperationBuilder.Condition;
import com.scalar.db.api.OperationBuilder.Consistency;
import com.scalar.db.api.OperationBuilder.PartitionKeyBuilder;
import com.scalar.db.api.OperationBuilder.TableBuilder;
import com.scalar.db.io.Key;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;

public class DeleteBuilder { // Delete操作的构建器类，用于通过流式API构建Delete对象，支持命名空间、表、分区键、聚类键、条件、一致性级别和属性等配置

  public static class Namespace // 命名空间构建类，作为DeleteBuilder的入口点，实现了Namespace和Table接口，支持设置命名空间或直接设置表名
      implements OperationBuilder.Namespace<Table>, OperationBuilder.Table<PartitionKey> {

    Namespace() {} // 私有构造函数，防止外部直接实例化，只能通过DeleteBuilder的静态方法获取

    @Override
    public Table namespace(String namespaceName) { // 设置命名空间名称，返回Table构建器以继续配置表名
      checkNotNull(namespaceName); // 校验命名空间名称不为空
      return new Table(namespaceName); // 创建并返回Table实例，传入命名空间名称
    }

    @Override
    public PartitionKey table(String tableName) { // 直接设置表名（跳过命名空间），返回PartitionKey构建器，命名空间为null
      checkNotNull(tableName); // 校验表名不为空
      return new PartitionKey(null, tableName); // 创建并返回PartitionKey实例，命名空间为null
    }
  }

  public static class Table extends TableBuilder<PartitionKey> { // 表构建类，继承自TableBuilder，用于在指定命名空间下配置表名

    private Table(String namespaceName) { // 私有构造函数，接收命名空间名称
      super(namespaceName); // 调用父类TableBuilder的构造函数，保存命名空间名称
    }

    @Override
    public PartitionKey table(String tableName) { // 设置表名，返回PartitionKey构建器以继续配置分区键
      checkNotNull(tableName); // 校验表名不为空
      return new PartitionKey(namespace, tableName); // 创建并返回PartitionKey实例，传入命名空间和表名
    }
  }

  public static class PartitionKey extends PartitionKeyBuilder<Buildable> { // 分区键构建类，继承自PartitionKeyBuilder，用于配置分区键后进入可构建状态

    private PartitionKey(@Nullable String namespace, String table) { // 私有构造函数，接收命名空间和表名
      super(namespace, table); // 调用父类PartitionKeyBuilder的构造函数，保存命名空间和表名
    }

    @Override
    public Buildable partitionKey(Key partitionKey) { // 设置分区键，返回Buildable实例以继续配置聚类键、条件等
      checkNotNull(partitionKey); // 校验分区键不为空
      return new Buildable(namespaceName, tableName, partitionKey); // 创建并返回Buildable实例，传入命名空间、表名和分区键
    }
  }

  public static class Buildable extends OperationBuilder.Buildable<Delete> // 可构建类，继承自OperationBuilder.Buildable，实现了多个接口以支持流式配置Delete操作的所有参数
      implements ClusteringKey<Buildable>, // 实现聚类键接口，支持设置聚类键
          Consistency<Buildable>, // 实现一致性接口，支持设置一致性级别
          Condition<Buildable>, // 实现条件接口，支持设置删除条件
          Attribute<Buildable>, // 实现属性接口，支持设置操作属性
          AbacReadTagAttribute<Buildable>, // 实现ABAC读标签接口，支持设置基于属性的访问控制读标签
          AbacWriteTagAttribute<Buildable> { // 实现ABAC写标签接口，支持设置基于属性的访问控制写标签
    @Nullable Key clusteringKey; // 聚类键，可为空，用于标识表中的特定行
    @Nullable com.scalar.db.api.Consistency consistency; // 一致性级别，可为空，控制读取时的一致性保证
    @Nullable MutationCondition condition; // 删除条件，可为空，用于条件删除
    final Map<String, String> attributes = new HashMap<>(); // 操作属性映射，用于存储ABAC标签等元数据

    private Buildable(@Nullable String namespace, String table, Key partitionKey) { // 私有构造函数，接收命名空间、表名和分区键
      super(namespace, table, partitionKey); // 调用父类OperationBuilder.Buildable的构造函数，保存命名空间、表名和分区键
    }

    @Override
    public Buildable clusteringKey(Key clusteringKey) { // 设置聚类键，用于精确定位要删除的行
      checkNotNull(clusteringKey); // 校验聚类键不为空
      this.clusteringKey = clusteringKey; // 保存聚类键
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable condition(MutationCondition condition) { // 设置删除条件，只有满足条件时才执行删除
      checkNotNull(condition); // 校验条件不为空
      this.condition = condition; // 保存删除条件
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable consistency(com.scalar.db.api.Consistency consistency) { // 设置一致性级别，控制读取时的一致性保证
      checkNotNull(consistency); // 校验一致性级别不为空
      this.consistency = consistency; // 保存一致性级别
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable attribute(String name, String value) { // 设置单个操作属性，用于存储元数据
      checkNotNull(name); // 校验属性名不为空
      checkNotNull(value); // 校验属性值不为空
      attributes.put(name, value); // 将属性名和值存入属性映射
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable attributes(Map<String, String> attributes) { // 批量设置操作属性
      checkNotNull(attributes); // 校验属性映射不为空
      this.attributes.putAll(attributes); // 将所有属性存入属性映射
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable readTag(String policyName, String readTag) { // 设置ABAC读标签，用于基于属性的访问控制
      checkNotNull(policyName); // 校验策略名称不为空
      checkNotNull(readTag); // 校验读标签不为空
      AbacOperationAttributes.setReadTag(attributes, policyName, readTag); // 通过AbacOperationAttributes工具类设置读标签
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable writeTag(String policyName, String writeTag) { // 设置ABAC写标签，用于基于属性的访问控制
      checkNotNull(policyName); // 校验策略名称不为空
      checkNotNull(writeTag); // 校验写标签不为空
      AbacOperationAttributes.setWriteTag(attributes, policyName, writeTag); // 通过AbacOperationAttributes工具类设置写标签
      return this; // 返回this以支持链式调用
    }

    @Override
    public Delete build() { // 构建Delete对象，完成所有配置后调用此方法创建Delete实例
      return new Delete( // 创建并返回Delete实例
          namespaceName, // 传入命名空间名称
          tableName, // 传入表名
          partitionKey, // 传入分区键
          clusteringKey, // 传入聚类键
          consistency, // 传入一致性级别
          ImmutableMap.copyOf(attributes), // 传入不可变的属性映射副本
          condition); // 传入删除条件
    }
  }

  public static class BuildableFromExisting extends Buildable // 基于现有Delete对象构建的构建器类，扩展了Buildable以支持修改现有Delete对象的所有属性
      implements OperationBuilder.Namespace<BuildableFromExisting>, // 实现命名空间接口，支持修改命名空间
          OperationBuilder.Table<BuildableFromExisting>, // 实现表接口，支持修改表名
          OperationBuilder.PartitionKey<BuildableFromExisting>, // 实现分区键接口，支持修改分区键
          ClearCondition<BuildableFromExisting>, // 实现清除条件接口，支持清除删除条件
          ClearClusteringKey<BuildableFromExisting>, // 实现清除聚类键接口，支持清除聚类键
          ClearNamespace<BuildableFromExisting>, // 实现清除命名空间接口，支持清除命名空间
          ClearAttribute<BuildableFromExisting>, // 实现清除属性接口，支持清除操作属性
          ClearAbacReadTagAttribute<BuildableFromExisting>, // 实现清除ABAC读标签接口，支持清除读标签
          ClearAbacWriteTagAttribute<BuildableFromExisting> { // 实现清除ABAC写标签接口，支持清除写标签

    BuildableFromExisting(Delete delete) { // 构造函数，接收现有的Delete对象以复制其属性
      super( // 调用父类Buildable的构造函数
          delete.forNamespace().orElse(null), // 从Delete对象获取命名空间，如果不存在则为null
          delete.forTable().orElse(null), // 从Delete对象获取表名，如果不存在则为null
          delete.getPartitionKey()); // 从Delete对象获取分区键
      this.clusteringKey = delete.getClusteringKey().orElse(null); // 从Delete对象获取聚类键，如果不存在则为null
      this.consistency = delete.getConsistency(); // 从Delete对象获取一致性级别
      this.condition = delete.getCondition().orElse(null); // 从Delete对象获取删除条件，如果不存在则为null
      this.attributes.putAll(delete.getAttributes()); // 将Delete对象的所有属性复制到属性映射中
    }

    @Override
    public BuildableFromExisting namespace(String namespaceName) { // 修改命名空间名称
      checkNotNull(namespaceName); // 校验命名空间名称不为空
      this.namespaceName = namespaceName; // 更新命名空间名称
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting table(String tableName) { // 修改表名
      checkNotNull(tableName); // 校验表名不为空
      this.tableName = tableName; // 更新表名
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting partitionKey(Key partitionKey) { // 修改分区键
      checkNotNull(partitionKey); // 校验分区键不为空
      this.partitionKey = partitionKey; // 更新分区键
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting clusteringKey(Key clusteringKey) { // 修改聚类键
      super.clusteringKey(clusteringKey); // 调用父类Buildable的clusteringKey方法
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting consistency(com.scalar.db.api.Consistency consistency) { // 修改一致性级别
      super.consistency(consistency); // 调用父类Buildable的consistency方法
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting attribute(String name, String value) { // 修改单个操作属性
      super.attribute(name, value); // 调用父类Buildable的attribute方法
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting attributes(Map<String, String> attributes) { // 批量修改操作属性
      super.attributes(attributes); // 调用父类Buildable的attributes方法
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable readTag(String policyName, String readTag) { // 修改ABAC读标签
      super.readTag(policyName, readTag); // 调用父类Buildable的readTag方法
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable writeTag(String policyName, String writeTag) { // 修改ABAC写标签
      super.writeTag(policyName, writeTag); // 调用父类Buildable的writeTag方法
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting condition(MutationCondition condition) { // 修改删除条件
      super.condition(condition); // 调用父类Buildable的condition方法
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting clearCondition() { // 清除删除条件
      this.condition = null; // 将删除条件设置为null
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting clearClusteringKey() { // 清除聚类键
      this.clusteringKey = null; // 将聚类键设置为null
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting clearNamespace() { // 清除命名空间
      this.namespaceName = null; // 将命名空间名称设置为null
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting clearAttributes() { // 清除所有操作属性
      this.attributes.clear(); // 清空属性映射
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting clearAttribute(String name) { // 清除指定的操作属性
      this.attributes.remove(name); // 从属性映射中移除指定名称的属性
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting clearReadTag(String policyName) { // 清除指定策略的ABAC读标签
      AbacOperationAttributes.clearReadTag(attributes, policyName); // 通过AbacOperationAttributes工具类清除读标签
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting clearReadTags() { // 清除所有ABAC读标签
      AbacOperationAttributes.clearReadTags(attributes); // 通过AbacOperationAttributes工具类清除所有读标签
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting clearWriteTag(String policyName) { // 清除指定策略的ABAC写标签
      AbacOperationAttributes.clearWriteTag(attributes, policyName); // 通过AbacOperationAttributes工具类清除写标签
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting clearWriteTags() { // 清除所有ABAC写标签
      AbacOperationAttributes.clearWriteTags(attributes); // 通过AbacOperationAttributes工具类清除所有写标签
      return this; // 返回this以支持链式调用
    }
  }
}
