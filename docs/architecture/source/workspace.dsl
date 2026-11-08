workspace "Parcel Delivery Tracking" "System context, container and application server component views, based on the project requirements and approved PoC." {
    !impliedRelationships false

    model {
        customer = person "Customer" "A person receiving parcels."
        employee = person "Employee" "A delivery company employee who processes parcels at distribution centers."
        administrator = person "Administrator" "A delivery company administrator who manages users and distribution centers."

        parcelTracking = softwareSystem "Parcel Delivery Tracking" "Manages shipments and provides current status, tracking history and status change notifications." {
            frontend = container "Blazor Frontend" "Server-side web interface for customers, employees and administrators. Retrieves tracking information and notifications via REST." "C# / Blazor Interactive Server"
            applicationServer = container "Application Server" "Exposes REST endpoints, applies business rules and publishes events after successful shipment status updates." "Java / Spring Boot"
            dataServer = container "Data Server" "Hosts the gRPC API, consumes status change events and persists data and customer notifications using EF Core." "C# / ASP.NET Core / EF Core"
            database = container "Database" "Stores application data, including shipments, timestamped status history and customer notifications." "PostgreSQL" {
                tags "Database"
            }
            messageBroker = container "Message Broker" "Routes shipment status change events from the application server to the data server through an exchange and a queue." "RabbitMQ" {
                tags "Message Broker"
            }
        }

        customer -> parcelTracking "Manages own account and views shipments, status and tracking history"
        employee -> parcelTracking "Registers shipments, records arrivals and departures, and updates statuses"
        administrator -> parcelTracking "Manages user accounts and distribution centers"
        parcelTracking -> customer "Notifies about shipment status changes"

        customer -> frontend "Manages own account, tracks shipments and views notifications" "HTTP(S) / SignalR"
        employee -> frontend "Registers shipments, records movements and updates statuses" "HTTP(S) / SignalR"
        administrator -> frontend "Manages user accounts and distribution centers" "HTTP(S) / SignalR"
        frontend -> applicationServer "Submits requests and retrieves tracking data and notifications" "REST / HTTP / JSON"
        applicationServer -> dataServer "Reads and writes application data, including notifications" "gRPC / HTTP/2 / Protobuf"
        dataServer -> database "Reads and writes application data, including notifications" "SQL / Npgsql"
        applicationServer -> messageBroker "Publishes saved shipment status changes" "AMQP / JSON"
        messageBroker -> dataServer "Delivers status change events for notification storage" "AMQP / JSON"

        // C3 scope: component design for shipment operations and status event publication.
        // Declared after the existing C1/C2 model to preserve its element and relationship IDs.
        !element applicationServer {
            shipmentApi = component "Shipment REST API" "Accepts create, track and status-update requests; validates input and returns HTTP responses and errors." "Java / Spring MVC"
            shipmentService = component "Shipment Service" "Coordinates shipment operations and enforces allowed status transitions." "Java / Spring Service"
            shipmentGrpcClient = component "Shipment gRPC Client" "Calls the data server through the generated shipment service stub." "Java / gRPC / Protobuf"
            statusPublisher = component "Status Event Publisher" "Publishes status change events after a successful status save." "Java / Spring AMQP / RabbitTemplate"
        }

        frontend -> shipmentApi "Creates, tracks and updates shipments" "REST / HTTP / JSON" {
            tags "C3 call"
        }
        shipmentApi -> shipmentService "Calls shipment operations" "Java method calls" {
            tags "C3 call"
        }
        shipmentService -> shipmentGrpcClient "Creates, reads and updates shipments" "Java method calls" {
            tags "C3 call"
        }
        shipmentGrpcClient -> dataServer "Calls shipment operations" "gRPC / HTTP/2 / Protobuf" {
            tags "C3 call"
        }
        shipmentService -> statusPublisher "After successful status save" "Java method call" {
            tags "C3 call"
        }
        statusPublisher -> messageBroker "Publishes status change events" "AMQP / JSON" {
            tags "C3 call"
        }
    }

    configuration {
        scope SoftwareSystem
    }

    views {
        properties {
            "structurizr.metadata" "false"
            "structurizr.description" "false"
        }

        systemContext parcelTracking "SystemContext" {
            title "Parcel Delivery Tracking - C1: System Context Diagram"
            include *
            autoLayout lr
        }

        container parcelTracking "Containers" {
            title "Parcel Delivery Tracking - C2: Container Diagram"
            include *
        }

        component applicationServer "ApplicationServerComponents" {
            title "Parcel Delivery Tracking - C3: Application Server - Shipment Flow"
            description "Component design for shipment operations and RabbitMQ status change event publication."
            include shipmentApi shipmentService shipmentGrpcClient statusPublisher frontend dataServer messageBroker
            // The broker-to-data-server path is described in C2, outside this C3 scope.
            exclude "relationship.source==messageBroker"
            autoLayout lr
        }

        styles {
            element "Person" {
                shape Person
                background #08427b
                color #ffffff
            }
            element "Software System" {
                background #1168bd
                color #ffffff
            }
            element "Container" {
                background #438dd5
                color #ffffff
            }
            element "Component" {
                background #85bbf0
                color #102a43
            }
            element "Database" {
                shape Cylinder
            }
            element "Message Broker" {
                shape Pipe
            }
            relationship "Relationship" {
                color #555555
            }
            relationship "C3 call" {
                dashed false
            }
        }
    }
}

