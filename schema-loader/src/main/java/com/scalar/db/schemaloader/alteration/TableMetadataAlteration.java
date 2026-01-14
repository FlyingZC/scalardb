package com.scalar.db.schemaloader.alteration;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.scalar.db.io.DataType;
import com.scalar.db.util.ImmutableLinkedHashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public class TableMetadataAlteration { // 表元数据变更类，用于封装表结构变更的所有信息，包括新增列、新增二级索引、删除二级索引等变更操作

  private final ImmutableLinkedHashSet<String> addedColumnNames; // 新增列名集合，使用不可变有序集合保存所有新增列的名称，保持插入顺序
  private final ImmutableMap<String, DataType> addedColumnDataTypes; // 新增列数据类型映射，键为列名，值为对应的数据类型，用于定义新增列的数据类型信息
  private final ImmutableSet<String> addedSecondaryIndexNames; // 新增二级索引名称集合，使用不可变集合保存所有新增的二级索引名称
  private final ImmutableSet<String> deletedSecondaryIndexNames; // 删除的二级索引名称集合，使用不可变集合保存所有需要删除的二级索引名称

  public TableMetadataAlteration( // 构造函数，初始化表元数据变更对象，接收所有变更信息并转换为不可变集合以保证线程安全
      LinkedHashSet<String> addedColumnNames, // 新增列名集合参数，包含所有需要新增的列名
      Map<String, DataType> addedColumnDataTypes, // 新增列数据类型映射参数，包含列名到数据类型的映射关系
      Set<String> addedSecondaryIndexNames, // 新增二级索引名称集合参数，包含所有需要新增的二级索引名称
      Set<String> deletedSecondaryIndexNames) { // 删除的二级索引名称集合参数，包含所有需要删除的二级索引名称
    this.addedColumnNames = new ImmutableLinkedHashSet<>(addedColumnNames); // 将传入的新增列名集合转换为不可变有序集合，确保数据不被外部修改
    this.addedColumnDataTypes = ImmutableMap.copyOf(addedColumnDataTypes); // 将传入的新增列数据类型映射转换为不可变映射，确保数据不被外部修改
    this.addedSecondaryIndexNames = ImmutableSet.copyOf(addedSecondaryIndexNames); // 将传入的新增二级索引名称集合转换为不可变集合，确保数据不被外部修改
    this.deletedSecondaryIndexNames = ImmutableSet.copyOf(deletedSecondaryIndexNames); // 将传入的删除二级索引名称集合转换为不可变集合，确保数据不被外部修改
  }

  public LinkedHashSet<String> getAddedColumnNames() { // 获取新增列名集合的方法，返回所有新增列的名称集合
    return addedColumnNames; // 返回新增列名集合，保持插入顺序的有序集合
  }

  public Map<String, DataType> getAddedColumnDataTypes() { // 获取新增列数据类型映射的方法，返回列名到数据类型的映射关系
    return addedColumnDataTypes; // 返回新增列数据类型映射，包含列名和对应的数据类型信息
  }

  public Set<String> getAddedSecondaryIndexNames() { // 获取新增二级索引名称集合的方法，返回所有新增的二级索引名称
    return addedSecondaryIndexNames; // 返回新增二级索引名称集合
  }

  public Set<String> getDeletedSecondaryIndexNames() { // 获取删除的二级索引名称集合的方法，返回所有需要删除的二级索引名称
    return deletedSecondaryIndexNames; // 返回删除的二级索引名称集合
  }

  public boolean hasAlterations() { // 判断是否存在表结构变更的方法，检查是否有任何新增列、新增索引或删除索引的操作
    return !addedColumnNames.isEmpty() // 检查新增列名集合是否不为空，如果有新增列则返回true
        || !addedSecondaryIndexNames.isEmpty() // 或检查新增二级索引名称集合是否不为空，如果有新增索引则返回true
        || !deletedSecondaryIndexNames.isEmpty(); // 或检查删除的二级索引名称集合是否不为空，如果有删除索引则返回true
  }
}