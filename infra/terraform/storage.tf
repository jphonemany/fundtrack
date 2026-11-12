# Three private buckets: the built Angular site, uploaded attachments, and deployment bundles.

data "aws_caller_identity" "current" {}

locals {
  bucket_prefix = "${var.project}-${data.aws_caller_identity.current.account_id}"
}

resource "aws_s3_bucket" "frontend" {
  bucket        = "${local.bucket_prefix}-frontend"
  force_destroy = true
}

resource "aws_s3_bucket" "attachments" {
  bucket        = "${local.bucket_prefix}-attachments"
  force_destroy = true
}

resource "aws_s3_bucket" "artifacts" {
  bucket        = "${local.bucket_prefix}-artifacts"
  force_destroy = true
}

locals {
  buckets = {
    frontend    = aws_s3_bucket.frontend.id
    attachments = aws_s3_bucket.attachments.id
    artifacts   = aws_s3_bucket.artifacts.id
  }
}

resource "aws_s3_bucket_public_access_block" "all" {
  for_each                = local.buckets
  bucket                  = each.value
  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_s3_bucket_server_side_encryption_configuration" "all" {
  for_each = local.buckets
  bucket   = each.value
  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm = "AES256"
    }
  }
}

resource "aws_s3_bucket_ownership_controls" "all" {
  for_each = local.buckets
  bucket   = each.value
  rule {
    object_ownership = "BucketOwnerEnforced"
  }
}

# Keep only recent deployment bundles so storage stays near zero.
resource "aws_s3_bucket_lifecycle_configuration" "artifacts" {
  bucket = aws_s3_bucket.artifacts.id
  rule {
    id     = "expire-old-bundles"
    status = "Enabled"
    filter {}
    expiration {
      days = 30
    }
  }
}

# Only CloudFront (through Origin Access Control) can read the site bucket.
resource "aws_s3_bucket_policy" "frontend" {
  bucket = aws_s3_bucket.frontend.id
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Sid       = "AllowCloudFrontRead"
      Effect    = "Allow"
      Principal = { Service = "cloudfront.amazonaws.com" }
      Action    = "s3:GetObject"
      Resource  = "${aws_s3_bucket.frontend.arn}/*"
      Condition = {
        StringEquals = { "AWS:SourceArn" = aws_cloudfront_distribution.site.arn }
      }
    }]
  })
  depends_on = [aws_s3_bucket_public_access_block.all]
}
