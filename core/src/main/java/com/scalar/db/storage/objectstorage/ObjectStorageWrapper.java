package com.scalar.db.storage.objectstorage;

import java.util.Optional;
import java.util.Set;
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe // 标记此接口的实现类必须是线程安全的，允许多线程并发调用
public interface ObjectStorageWrapper { // 对象存储包装器接口，定义了对对象存储的基本操作抽象，用于在ScalarDB中封装底层对象存储的访问逻辑

  /**
   * Get the object from the storage.
   *
   * @param key the key of the object
   * @throws ObjectStorageWrapperException if an error occurs
   * @return the object and its version wrapped in an Optional if found, otherwise an empty Optional
   */
  Optional<ObjectStorageWrapperResponse> get(String key) throws ObjectStorageWrapperException; // 根据指定的键从对象存储中获取对象，返回包含对象内容和版本信息的Optional，如果不存在则返回空Optional

  /**
   * Get object keys with the specified prefix.
   *
   * @param prefix the prefix of the keys
   * @throws ObjectStorageWrapperException if an error occurs
   * @return the set of keys with the specified prefix
   */
  Set<String> getKeys(String prefix) throws ObjectStorageWrapperException; // 获取具有指定前缀的所有对象键集合，用于批量查询或扫描操作

  /**
   * Insert the object into the storage.
   *
   * @param key the key of the object
   * @param object the object to insert
   * @throws PreconditionFailedException if the object already exists
   * @throws ObjectStorageWrapperException if an error occurs
   */
  void insert(String key, String object) throws ObjectStorageWrapperException; // 向对象存储中插入新对象，如果键已存在则抛出PreconditionFailedException，实现幂等性检查

  /**
   * Update the object in the storage if the version matches.
   *
   * @param key the key of the object
   * @param object the updated object
   * @param version the expected version of the object
   * @throws PreconditionFailedException if the version does not match or the object does not exist
   * @throws ObjectStorageWrapperException if an error occurs
   */
  void update(String key, String object, String version) throws ObjectStorageWrapperException; // 使用乐观并发控制更新对象，仅当版本匹配时才执行更新，防止并发修改冲突

  /**
   * Delete the object from the storage.
   *
   * @param key the key of the object
   * @throws PreconditionFailedException if the object does not exist
   * @throws ObjectStorageWrapperException if an error occurs
   */
  void delete(String key) throws ObjectStorageWrapperException; // 从对象存储中删除指定键的对象，如果对象不存在则抛出PreconditionFailedException

  /**
   * Delete the object from the storage if the version matches.
   *
   * @param key the key of the object
   * @param version the expected version of the object
   * @throws PreconditionFailedException if the version does not match or the object does not exist
   * @throws ObjectStorageWrapperException if an error occurs
   */
  void delete(String key, String version) throws ObjectStorageWrapperException; // 使用乐观并发控制删除对象，仅当版本匹配时才执行删除，确保删除的是正确的版本

  /**
   * Delete objects with the specified prefix from the storage. <br>
   * <br>
   * <strong>Attention:</strong> This method does not guarantee atomicity and is assumed to be used
   * where concurrent operations do not occur.
   *
   * @param prefix the prefix of the objects to delete
   * @throws ObjectStorageWrapperException if an error occurs
   */
  void deleteByPrefix(String prefix) throws ObjectStorageWrapperException; // 批量删除具有指定前缀的所有对象，此操作不保证原子性，应在无并发操作的场景下使用

  /**
   * Close the storage wrapper.
   *
   * @throws ObjectStorageWrapperException if an error occurs
   */
  void close() throws ObjectStorageWrapperException; // 关闭对象存储包装器，释放相关资源，结束与底层存储的连接
}
