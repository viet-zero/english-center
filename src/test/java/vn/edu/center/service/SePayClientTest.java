package vn.edu.center.service;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
class SePayClientTest {
    @Test void qrContainsOnlyTransferDetailsAndWebhookUsesItsOwnKey() {
        var client=new SePayClient("unit-webhook-secret","0123456789","MBBank");
        var link=client.create(123456,10000);
        assertTrue(link.checkoutUrl().startsWith("https://vietqr.app/img?"));
        assertTrue(link.checkoutUrl().contains("acc=0123456789"));
        assertTrue(link.checkoutUrl().contains("amount=10000"));
        assertTrue(link.checkoutUrl().contains("des=EC123456"));
        assertFalse(link.checkoutUrl().contains("unit-webhook-secret"));
        assertTrue(client.authorize("Apikey unit-webhook-secret"));
        assertFalse(client.authorize(null));assertFalse(client.authorize("Apikey wrong"));
        assertFalse(new SePayClient("","","").authorize("Apikey "));
    }
    @Test void missingConfigurationNeverReturnsAnInventedPaymentLink() {
        assertThrows(IllegalStateException.class,()->new SePayClient("","","").create(123,10000));
        assertThrows(IllegalArgumentException.class,()->new SePayClient("key","1234","BANK").create(123,0));
    }
    @Test void transferQrDoesNotRequireAWebhookSubscription() {
        var client=new SePayClient("","0123456789","MBBank");
        assertNotNull(client.create(123,100000).checkoutUrl());
        assertFalse(client.authorize("Apikey anything"));
    }

}
