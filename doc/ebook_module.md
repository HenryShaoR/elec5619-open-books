# eBook 独立模块初版

eBook 后端代码在 `backend/src/main/java/elec5619_lab07_group02/bookStore/ebook/`；数据库迁移是 `V15__ebook_assets.sql`。前端上传页面/API 是 `AddEbookPage.tsx` 和 `api/ebooks.ts`。顾客端已有 `/ebooks` 浏览页和 `/ebooks/:id` 详情页，可查看书目与买／借价格。共享前端已注册路由，并在纸书上传页加入 Paper Book / eBook 页签和 ISBN 格式提示。共享后端未修改。

## 已有接口

| Method | Path | 用途 |
| --- | --- | --- |
| GET | `/api/admin/ebooks/lookup/{isbn}` | 管理员 ISBN 元数据查询，并返回 `PAPER`、`EBOOK` 或 `UNKNOWN` 格式。 |
| POST | `/api/admin/ebooks` | 管理员以 `multipart/form-data` 上传 `book` JSON 和 `epub` 文件。 |
| GET | `/api/ebooks` | 独立 eBook 书目，不依赖纸书库存查询。 |
| GET | `/api/ebooks/{editionId}` | 获取单本 eBook 的公开信息和买/借价格。 |

订单后端可注入 `EbookOrderPort`，调用 `quote(editionId, EbookOrderQuote.Mode.BUY/BORROW)`。返回 `editionId`、模式、书名、ISBN、封面、服务端单价；选项不存在时拒绝。报价不包含私有 S3 key，eBook 不占用实体副本库存。

上传校验 ISBN-13、格式、价格和最多 25 MB 的 EPUB；Open Library 缺少格式时返回 `UNKNOWN`，提醒人工确认。EPUB 使用 AWS SDK 的 S3 兼容 API 写入独立私有 bucket；公开响应只含价格和书目信息，不含对象 key 或 URL。

## 留给负责共享页面的组员接入

1. 管理端已注册 eBook 上传路由和页签。纸书页面调用 `GET /api/admin/ebooks/lookup/{isbn}`，遇到 `EBOOK` 时提示切换；纸书 POST 后端仍需由纸书模块负责人加服务端反向拦截，防止绕过页面直接提交。
2. eBook 上传页面与 POST API 对 `PAPER` ISBN 做拦截；`UNKNOWN` 仍允许管理员自行确认格式。
3. 顾客可通过纸书目录上的 eBooks 入口浏览独立数字目录。需要 eBook 出现在 `/gallery` 同一组搜索结果时，由书目负责人合并 `GET /api/ebooks` 的结果，或扩展原书目接口。当前纸书查询不包含 eBook。
4. 购物车负责人可将 `EbookOfferPicker` 的 `onChoose({ editionId, mode, price })` 接到购物车；`price` 仅供显示，订单必须再调用 `EbookOrderPort.quote` 重新核价。购物车的稳定键是 `editionId + mode`。
5. 订单负责人保存报价快照（书名、ISBN、封面、单价、模式）、订单日期、实付金额与状态。购买历史负责人从订单记录查询这些字段；不要从当前 eBook 目录重新计算旧价格。支付模块只对接订单的 `orderId + persisted amount + currency + idempotency key`，验证支付回调后通知订单；不直接访问 eBook 或 S3。
6. 付款成功后由订单模块建立 BUY 永久权益或 BORROW 限时权益，供下载/阅读入口和评论资格校验。借阅期限、权益表及下载鉴权尚待订单负责人确定；当前不能向浏览器提供 EPUB 或对象 key。

## 本地 RustFS

独立 Compose 文件：`backend/ebook/docker-compose.rustfs.yml`。此新克隆目录不包含被忽略的 `backend/.env`；从旧工作目录安全迁入自己的本机配置，或根据 `backend/ebook/.env.example` 配置本机 eBook 凭据、bucket 和端点。不要提交真实凭据。在 `backend/ebook` 目录执行：

```powershell
docker compose --env-file ../.env -f docker-compose.rustfs.yml up -d
```

Docker Desktop 已安装；本轮未启动 RustFS。后端若在原 Compose 容器内运行，需将容器的 `EBOOK_S3_ENDPOINT_URL` 设为 `http://host.docker.internal:9000`；本机直接运行后端则使用 `.env` 中的 localhost。后端原有数据库、Redis、邮件变量还需照原项目配置。

尚未实现付款后的授权下载、借阅期限、购买历史、删除书目时的对象回收。这些需要订单模块的权益模型。
