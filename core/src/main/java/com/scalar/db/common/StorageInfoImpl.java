package com.scalar.db.common;

import com.google.common.base.MoreObjects;
import com.scalar.db.api.StorageInfo;
import java.util.Objects;
import javax.annotation.concurrent.Immutable;

@Immutable
public class StorageInfoImpl implements StorageInfo { // StorageInfo接口的不可变实现类，用于封装底层存储系统的元数据信息，包括存储名称、原子性单位、最大原子操作数量以及虚拟表读取一致性保证等关键配置信息

  private final String storageName; // 存储系统名称标识，用于区分不同的存储实现（如Cassandra、DynamoDB、JDBC等），在ScalarDB框架中用于路由和识别特定的存储后端
  private final MutationAtomicityUnit mutationAtomicityUnit; // 变更操作的原子性单位，定义了在单个原子操作中可以跨越的边界范围（如PARTITION、ROW等），直接影响事务的一致性保证和性能权衡
  private final int maxAtomicMutationsCount; // 单个原子操作中允许的最大变更操作数量限制，用于防止过大的事务操作导致性能问题或超出底层存储系统的能力范围
  private final boolean consistentVirtualTableReadGuaranteed; // 是否保证虚拟表读取的一致性，虚拟表是ScalarDB提供的逻辑表抽象，此标志指示底层存储是否能确保跨多个物理表的读取操作满足一致性要求

  public StorageInfoImpl( // 构造函数，初始化存储信息对象的所有核心属性，所有参数一旦设置即不可修改（由@Immutable注解保证线程安全）
      String storageName, // 存储系统名称参数，用于标识底层存储类型
      MutationAtomicityUnit mutationAtomicityUnit, // 原子性单位参数，定义变更操作的原子性边界
      int maxAtomicMutationsCount, // 最大原子操作数量参数，限制单个事务的规模
      boolean consistentVirtualTableReadGuaranteed) { // 虚拟表读取一致性保证参数，指示是否支持一致的虚拟表读取
    this.storageName = storageName; // 将传入的存储名称赋值给成员变量
    this.mutationAtomicityUnit = mutationAtomicityUnit; // 将传入的原子性单位赋值给成员变量
    this.maxAtomicMutationsCount = maxAtomicMutationsCount; // 将传入的最大原子操作数量赋值给成员变量
    this.consistentVirtualTableReadGuaranteed = consistentVirtualTableReadGuaranteed; // 将传入的虚拟表读取一致性标志赋值给成员变量
  }

  @Override
  public String getStorageName() { // 获取存储系统名称的方法，返回底层存储的标识符
    return storageName; // 返回存储名称成员变量
  }

  @Override
  public MutationAtomicityUnit getMutationAtomicityUnit() { // 获取变更操作原子性单位的方法，返回定义的原子性边界类型
    return mutationAtomicityUnit; // 返回原子性单位成员变量
  }

  @Override
  public int getMaxAtomicMutationsCount() { // 获取最大原子操作数量的方法，返回单个原子操作允许的最大变更数
    return maxAtomicMutationsCount; // 返回最大原子操作数量成员变量
  }

  @Override
  public boolean isConsistentVirtualTableReadGuaranteed() { // 检查是否保证虚拟表读取一致性的方法，用于判断底层存储是否支持一致的虚拟表读取
    return consistentVirtualTableReadGuaranteed; // 返回虚拟表读取一致性保证标志成员变量
  }

  @Override
  public boolean equals(Object o) { // 重写equals方法，用于比较两个StorageInfoImpl对象是否相等，基于所有核心属性进行深度比较
    if (this == o) { // 首先检查是否为同一个对象引用（内存地址相同）
      return true; // 如果是同一个对象，直接返回true
    }
    if (!(o instanceof StorageInfoImpl)) { // 检查传入对象是否为StorageInfoImpl类型
      return false; // 如果类型不匹配，返回false
    }
    StorageInfoImpl that = (StorageInfoImpl) o; // 将传入对象强转换为StorageInfoImpl类型以便访问其属性
    return getMaxAtomicMutationsCount() == that.getMaxAtomicMutationsCount() // 比较最大原子操作数量是否相等
        && Objects.equals(getStorageName(), that.getStorageName()) // 比较存储名称是否相等（使用Objects.equals处理null情况）
        && getMutationAtomicityUnit() == that.getMutationAtomicityUnit() // 比较原子性单位是否相等（枚举类型可以直接用==比较）
        && isConsistentVirtualTableReadGuaranteed() // 比较虚拟表读取一致性保证标志是否相等
            == that.isConsistentVirtualTableReadGuaranteed(); // 继续比较虚拟表读取一致性保证标志
  }

  @Override
  public int hashCode() { // 重写hashCode方法，基于所有核心属性生成哈希码，确保与equals方法保持一致（相等的对象必须有相等的哈希码）
    return Objects.hash( // 使用Objects.hash方法基于多个属性生成组合哈希码
        getStorageName(), // 将存储名称纳入哈希计算
        getMutationAtomicityUnit(), // 将原子性单位纳入哈希计算
        getMaxAtomicMutationsCount(), // 将最大原子操作数量纳入哈希计算
        isConsistentVirtualTableReadGuaranteed()); // 将虚拟表读取一致性保证标志纳入哈希计算
  }

  @Override
  public String toString() { // 重写toString方法，生成对象的字符串表示，便于日志记录和调试
    return MoreObjects.toStringHelper(this) // 使用Google Guava的MoreObjects工具类构建格式化的字符串输出
        .add("storageName", storageName) // 添加存储名称字段到输出字符串
        .add("mutationAtomicityUnit", mutationAtomicityUnit) // 添加原子性单位字段到输出字符串
        .add("maxAtomicMutationsCount", maxAtomicMutationsCount) // 添加最大原子操作数量字段到输出字符串
        .add("consistentVirtualTableReadGuaranteed", consistentVirtualTableReadGuaranteed) // 添加虚拟表读取一致性保证标志字段到输出字符串
        .toString(); // 生成最终的字符串表示
  }
}
