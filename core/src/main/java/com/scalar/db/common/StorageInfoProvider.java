package com.scalar.db.common;

import com.scalar.db.api.DistributedStorageAdmin;
import com.scalar.db.api.StorageInfo;
import com.scalar.db.exception.storage.ExecutionException;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe
public class StorageInfoProvider { // 存储信息提供者类，负责缓存并提供命名空间的存储信息，使用线程安全设计确保多线程环境下的正确性

  private final DistributedStorageAdmin admin; // 分布式存储管理器引用，用于与底层存储系统交互获取存储信息

  // Cache to store storage information. A map namespace to StorageInfo.
  private final ConcurrentMap<String, StorageInfo> storageInfoCache = new ConcurrentHashMap<>(); // 存储信息缓存，使用并发哈希表实现线程安全，键为命名空间名称，值为对应的存储信息对象

  @SuppressFBWarnings("EI_EXPOSE_REP2")
  public StorageInfoProvider(DistributedStorageAdmin admin) { // 构造函数，接收分布式存储管理器实例并初始化提供者
    this.admin = admin; // 将传入的存储管理器引用赋值给成员变量，用于后续获取存储信息
  }

  public StorageInfo getStorageInfo(String namespace) throws ExecutionException { // 获取指定命名空间的存储信息，使用缓存机制避免重复查询，如果缓存不存在则调用内部方法获取
    try { // 开始异常捕获，处理可能的运行时异常
      return storageInfoCache.computeIfAbsent(namespace, this::getStorageInfoInternal); // 使用原子操作从缓存中获取存储信息，如果不存在则调用内部方法获取并存入缓存
    } catch (RuntimeException e) { // 捕获运行时异常，处理内部方法包装的异常
      if (e.getCause() instanceof ExecutionException) { // 检查异常原因是否为执行异常
        throw (ExecutionException) e.getCause(); // 如果是执行异常则向上抛出原始异常
      }
      throw e; // 如果不是执行异常则重新抛出运行时异常
    }
  }

  private StorageInfo getStorageInfoInternal(String namespace) { // 内部方法，实际执行从存储管理器获取存储信息的操作
    try { // 开始异常捕获，处理存储操作可能抛出的执行异常
      return admin.getStorageInfo(namespace); // 调用存储管理器的getStorageInfo方法获取指定命名空间的存储信息
    } catch (ExecutionException e) { // 捕获执行异常
      throw new RuntimeException(e); // 将执行异常包装为运行时异常抛出，以便外部方法能够正确识别和处理
    }
  }
}
