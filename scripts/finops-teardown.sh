#!/usr/bin/env bash
# =====================================================================
# FinOps teardown for the EEI6369 lab stack (ap-southeast-1).
# Deletes, in dependency order: EC2 -> RDS -> DB subnet group ->
# parameter group -> ECR repo -> security groups -> subnets ->
# route tables -> IGW -> VPC. Run AFTER the viva/demo.
#
# Usage:  REGION=ap-southeast-1 ./scripts/finops-teardown.sh
# Requires: AWS CLI v2 with credentials for account 533267378728.
# =====================================================================
set -euo pipefail

REGION="${REGION:-ap-southeast-1}"
VPC_NAME="lab-assessment-vpc"
DB_ID="store-db"
DB_SUBNET_GROUP="lab-assessment-db-subnet-group"
DB_PARAM_GROUP="lab-assessment-postgres-params"
ECR_REPO="store-management-api"
aws() { command aws --region "$REGION" "$@"; }

VPC_ID=$(aws ec2 describe-vpcs --filters "Name=tag:Name,Values=$VPC_NAME" \
  --query 'Vpcs[0].VpcId' --output text)
echo "Target VPC: $VPC_ID"
[[ "$VPC_ID" == "None" ]] && { echo "VPC not found - nothing to do"; exit 0; }

echo "1/9 Terminating EC2 instances in the VPC"
IDS=$(aws ec2 describe-instances --filters "Name=vpc-id,Values=$VPC_ID" \
  "Name=instance-state-name,Values=pending,running,stopping,stopped" \
  --query 'Reservations[].Instances[].InstanceId' --output text)
if [[ -n "$IDS" ]]; then
  aws ec2 terminate-instances --instance-ids $IDS >/dev/null
  aws ec2 wait instance-terminated --instance-ids $IDS
fi

echo "2/9 Deleting RDS instance $DB_ID (final snapshot kept for evidence)"
if aws rds describe-db-instances --db-instance-identifier "$DB_ID" >/dev/null 2>&1; then
  aws rds delete-db-instance --db-instance-identifier "$DB_ID" \
    --final-db-snapshot-identifier "${DB_ID}-final-$(date +%Y%m%d%H%M)" \
    --delete-automated-backups >/dev/null
  aws rds wait db-instance-deleted --db-instance-identifier "$DB_ID"
fi

echo "3/9 Deleting DB subnet group and parameter group"
aws rds delete-db-subnet-group --db-subnet-group-name "$DB_SUBNET_GROUP" || true
aws rds delete-db-parameter-group --db-parameter-group-name "$DB_PARAM_GROUP" || true

echo "4/9 Deleting ECR repository $ECR_REPO (and its images)"
aws ecr delete-repository --repository-name "$ECR_REPO" --force >/dev/null || true

echo "5/9 Deleting non-default security groups"
for SG in $(aws ec2 describe-security-groups --filters "Name=vpc-id,Values=$VPC_ID" \
    --query "SecurityGroups[?GroupName!='default'].GroupId" --output text); do
  # remove cross-references (DB-SG references App-SG) before deleting
  aws ec2 revoke-security-group-ingress --group-id "$SG" --ip-permissions \
    "$(aws ec2 describe-security-groups --group-ids "$SG" --query 'SecurityGroups[0].IpPermissions')" >/dev/null 2>&1 || true
done
for SG in $(aws ec2 describe-security-groups --filters "Name=vpc-id,Values=$VPC_ID" \
    --query "SecurityGroups[?GroupName!='default'].GroupId" --output text); do
  aws ec2 delete-security-group --group-id "$SG"
done

echo "6/9 Deleting subnets"
for SN in $(aws ec2 describe-subnets --filters "Name=vpc-id,Values=$VPC_ID" \
    --query 'Subnets[].SubnetId' --output text); do
  aws ec2 delete-subnet --subnet-id "$SN"
done

echo "7/9 Deleting custom route tables"
for RT in $(aws ec2 describe-route-tables --filters "Name=vpc-id,Values=$VPC_ID" \
    --query 'RouteTables[?length(Associations[?Main==`true`])==`0`].RouteTableId' --output text); do
  aws ec2 delete-route-table --route-table-id "$RT"
done

echo "8/9 Detaching and deleting the Internet Gateway"
for IGW in $(aws ec2 describe-internet-gateways --filters "Name=attachment.vpc-id,Values=$VPC_ID" \
    --query 'InternetGateways[].InternetGatewayId' --output text); do
  aws ec2 detach-internet-gateway --internet-gateway-id "$IGW" --vpc-id "$VPC_ID"
  aws ec2 delete-internet-gateway --internet-gateway-id "$IGW"
done

echo "9/9 Deleting VPC $VPC_ID"
aws ec2 delete-vpc --vpc-id "$VPC_ID"

echo "--- Verification (all should be empty) ---"
aws ec2 describe-vpcs --filters "Name=tag:Name,Values=$VPC_NAME" --query 'Vpcs[].VpcId' --output text
aws rds describe-db-instances --query "DBInstances[?DBInstanceIdentifier=='$DB_ID'].DBInstanceStatus" --output text
aws ec2 describe-instances --filters "Name=instance-state-name,Values=running" --query 'Reservations[].Instances[].InstanceId' --output text
aws ec2 describe-addresses --query 'Addresses[].PublicIp' --output text
echo "Teardown complete. Check Billing > Bills in 24h for residual charges."
