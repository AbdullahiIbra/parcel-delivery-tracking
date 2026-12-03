using Microsoft.EntityFrameworkCore.Migrations;

#nullable disable

namespace ParcelDeliveryTracking.DataServer.Migrations
{
    /// <inheritdoc />
    public partial class AddShipmentDetails : Migration
    {
        /// <inheritdoc />
        protected override void Up(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.DropForeignKey(
                name: "FK_StatusHistories_Shipments_ShipmentId",
                table: "StatusHistories");

            migrationBuilder.AddColumn<int>(
                name: "CustomerId",
                table: "Shipments",
                type: "integer",
                nullable: true);

            migrationBuilder.AddColumn<decimal>(
                name: "HeightCm",
                table: "Shipments",
                type: "numeric(10,2)",
                precision: 10,
                scale: 2,
                nullable: true);

            migrationBuilder.AddColumn<decimal>(
                name: "LengthCm",
                table: "Shipments",
                type: "numeric(10,2)",
                precision: 10,
                scale: 2,
                nullable: true);

            migrationBuilder.AddColumn<string>(
                name: "ParcelDescription",
                table: "Shipments",
                type: "text",
                nullable: true);

            migrationBuilder.AddColumn<string>(
                name: "RecipientCity",
                table: "Shipments",
                type: "text",
                nullable: true);

            migrationBuilder.AddColumn<string>(
                name: "RecipientCountry",
                table: "Shipments",
                type: "text",
                nullable: true);

            migrationBuilder.AddColumn<string>(
                name: "RecipientEmail",
                table: "Shipments",
                type: "text",
                nullable: true);

            migrationBuilder.AddColumn<string>(
                name: "RecipientPhoneNumber",
                table: "Shipments",
                type: "text",
                nullable: true);

            migrationBuilder.AddColumn<string>(
                name: "RecipientPostalCode",
                table: "Shipments",
                type: "text",
                nullable: true);

            migrationBuilder.AddColumn<string>(
                name: "RecipientStreetAddress",
                table: "Shipments",
                type: "text",
                nullable: true);

            migrationBuilder.AddColumn<string>(
                name: "SenderCity",
                table: "Shipments",
                type: "text",
                nullable: true);

            migrationBuilder.AddColumn<string>(
                name: "SenderCountry",
                table: "Shipments",
                type: "text",
                nullable: true);

            migrationBuilder.AddColumn<string>(
                name: "SenderEmail",
                table: "Shipments",
                type: "text",
                nullable: true);

            migrationBuilder.AddColumn<string>(
                name: "SenderPhoneNumber",
                table: "Shipments",
                type: "text",
                nullable: true);

            migrationBuilder.AddColumn<string>(
                name: "SenderPostalCode",
                table: "Shipments",
                type: "text",
                nullable: true);

            migrationBuilder.AddColumn<string>(
                name: "SenderStreetAddress",
                table: "Shipments",
                type: "text",
                nullable: true);

            migrationBuilder.AddColumn<decimal>(
                name: "Weight",
                table: "Shipments",
                type: "numeric(10,2)",
                precision: 10,
                scale: 2,
                nullable: true);

            migrationBuilder.AddColumn<decimal>(
                name: "WidthCm",
                table: "Shipments",
                type: "numeric(10,2)",
                precision: 10,
                scale: 2,
                nullable: true);

            migrationBuilder.CreateIndex(
                name: "IX_Shipments_CustomerId",
                table: "Shipments",
                column: "CustomerId");

            migrationBuilder.CreateIndex(
                name: "IX_Shipments_TrackingNumber",
                table: "Shipments",
                column: "TrackingNumber",
                unique: true);

            migrationBuilder.AddForeignKey(
                name: "FK_Shipments_Users_CustomerId",
                table: "Shipments",
                column: "CustomerId",
                principalTable: "Users",
                principalColumn: "Id",
                onDelete: ReferentialAction.Restrict);

            migrationBuilder.AddForeignKey(
                name: "FK_StatusHistories_Shipments_ShipmentId",
                table: "StatusHistories",
                column: "ShipmentId",
                principalTable: "Shipments",
                principalColumn: "Id",
                onDelete: ReferentialAction.Restrict);
        }

        /// <inheritdoc />
        protected override void Down(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.DropForeignKey(
                name: "FK_Shipments_Users_CustomerId",
                table: "Shipments");

            migrationBuilder.DropForeignKey(
                name: "FK_StatusHistories_Shipments_ShipmentId",
                table: "StatusHistories");

            migrationBuilder.DropIndex(
                name: "IX_Shipments_CustomerId",
                table: "Shipments");

            migrationBuilder.DropIndex(
                name: "IX_Shipments_TrackingNumber",
                table: "Shipments");

            migrationBuilder.DropColumn(
                name: "CustomerId",
                table: "Shipments");

            migrationBuilder.DropColumn(
                name: "HeightCm",
                table: "Shipments");

            migrationBuilder.DropColumn(
                name: "LengthCm",
                table: "Shipments");

            migrationBuilder.DropColumn(
                name: "ParcelDescription",
                table: "Shipments");

            migrationBuilder.DropColumn(
                name: "RecipientCity",
                table: "Shipments");

            migrationBuilder.DropColumn(
                name: "RecipientCountry",
                table: "Shipments");

            migrationBuilder.DropColumn(
                name: "RecipientEmail",
                table: "Shipments");

            migrationBuilder.DropColumn(
                name: "RecipientPhoneNumber",
                table: "Shipments");

            migrationBuilder.DropColumn(
                name: "RecipientPostalCode",
                table: "Shipments");

            migrationBuilder.DropColumn(
                name: "RecipientStreetAddress",
                table: "Shipments");

            migrationBuilder.DropColumn(
                name: "SenderCity",
                table: "Shipments");

            migrationBuilder.DropColumn(
                name: "SenderCountry",
                table: "Shipments");

            migrationBuilder.DropColumn(
                name: "SenderEmail",
                table: "Shipments");

            migrationBuilder.DropColumn(
                name: "SenderPhoneNumber",
                table: "Shipments");

            migrationBuilder.DropColumn(
                name: "SenderPostalCode",
                table: "Shipments");

            migrationBuilder.DropColumn(
                name: "SenderStreetAddress",
                table: "Shipments");

            migrationBuilder.DropColumn(
                name: "Weight",
                table: "Shipments");

            migrationBuilder.DropColumn(
                name: "WidthCm",
                table: "Shipments");

            migrationBuilder.AddForeignKey(
                name: "FK_StatusHistories_Shipments_ShipmentId",
                table: "StatusHistories",
                column: "ShipmentId",
                principalTable: "Shipments",
                principalColumn: "Id",
                onDelete: ReferentialAction.Cascade);
        }
    }
}
