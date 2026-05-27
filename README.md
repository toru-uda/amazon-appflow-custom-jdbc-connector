# Amazon AppFlow Custom JDBC Connector for SQLite

## 概要
このドキュメントは、本リポジトリの AppFlow カスタム JDBC コネクタを SQLite 専用で利用するための手順をまとめたものです。

このリポジトリは、もともと MySQL 専用だった AppFlow カスタム JDBC コネクタ実装を、SQLite 専用で利用できるように改造したものです。

元のドキュメントは [README_ORGINAL.md](README_ORGINAL.md) を参照してください。

現在の実装では、サポートする JDBC ドライバは `sqlite` のみです。MySQL など他のデータベースはサポートしていません。

## 前提
- AWS CLI
- SAM CLI
- Java 11
- Maven
- Lambda 実行環境で参照できる SQLite データベースファイル

## 制約
- `driver` は `sqlite` 固定です。
- `database` には SQLite ファイルのローカルパスを指定します。
- `:memory:` はサポートしていません。
- Lambda で書き込みを行う場合、実行環境で書き込み可能なパスを使用してください。一般的には `/tmp` 配下を使用します。
- `hostname` / `port` / `username` / `password` は設定互換性のため残っていますが、SQLite では使用しません。

## シークレット設定
AppFlow から本コネクタを利用する場合、AWS Secrets Manager にカスタム認証情報を登録します。

例:

```json
{
  "driver": "sqlite",
  "database": "/tmp/appflow-sample.db",
  "hostname": "",
  "port": "",
  "username": "",
  "password": ""
}
```

項目の意味:
- `driver`: 必ず `sqlite`
- `database`: SQLite データベースファイルのパス
- `hostname` / `port` / `username` / `password`: 未使用

## ビルド
以下のコマンドでビルドできます。

```bash
mvn package
```

ユニットテストを含めて確認する場合は次を実行します。

```bash
mvn test
```

## デプロイ
初回デプロイは以下を実行します。

```bash
mvn package
sam deploy --guided
```

必要に応じて以下を指定してください。
- Stack Name
- AWS Region
- CAPABILITY_IAM

## AppFlow での利用
AppFlow 側ではカスタムコネクタの認証情報として Secrets Manager の ARN を指定します。

想定する接続設定:
- Driver: `sqlite`
- Database Path: `/tmp/appflow-sample.db`

互換性のため表示される可能性がある以下の項目は未使用です。
- Hostname
- Port
- Username
- Password

## サポートしている操作
SQLite 実装では以下の処理をサポートしています。
- 接続検証
- テーブル一覧取得
- テーブル定義取得
- データ取得
- データ書き込み
  - `INSERT`
  - `UPDATE`
  - `UPSERT` (`INSERT OR REPLACE`)

## 実装上の注意
- テーブル定義取得は `PRAGMA table_info` を使用します。
- ページングは `LIMIT ... OFFSET ...` を使用します。
- 識別子はダブルクォートでエスケープします。
- `UPSERT` は SQLite の `INSERT OR REPLACE` を使用します。

## 動作確認
最低限、以下を確認してください。

```bash
mvn test
```

テストでは以下を検証しています。
- SQLite への接続
- テーブル一覧取得
- 主キーを含むスキーマ取得
- `LIMIT` / `OFFSET` を使ったデータ取得
- `INSERT` / `UPDATE` / `UPSERT`
- 認証設定が SQLite 専用になっていること

## トラブルシューティング
### `Only sqlite is supported` が返る
Secrets Manager の `driver` が `sqlite` 以外になっています。`driver` を `sqlite` に修正してください。

### `SQLite database path is required` が返る
Secrets Manager の `database` が未設定です。SQLite ファイルの絶対パスを指定してください。

### データベースファイルを開けない
指定パスにファイルが存在しない、または Lambda 実行環境から参照できない可能性があります。`/tmp` など実行環境で利用可能なパスを確認してください。

## 関連ファイル
- `src/main/java/org/custom/connector/jdbc/client/SQLiteClient.java`
- `src/main/java/org/custom/connector/jdbc/client/JDBCClientFactory.java`
- `src/main/java/org/custom/connector/jdbc/config/JDBCAuthConfig.java`
- `PLAN.md`