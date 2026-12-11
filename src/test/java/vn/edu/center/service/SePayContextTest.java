package vn.edu.center.service;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class SePayContextTest {
 @Test void enablingDemoCapabilityDoesNotTurnRealQrIntoDemo(){
  var client=new SePayClient("test-key-not-real","1234567890","TESTBANK",true);
  var real=client.createForOrder(123,100000,false);var demo=client.createForOrder(124,100000,true);
  assertThat(real.paymentLinkId()).isEqualTo("sepay-123");assertThat(real.checkoutUrl()).contains("https://vietqr.app/img");
  assertThat(demo.paymentLinkId()).isEqualTo("sepay-demo-124");assertThat(demo.checkoutUrl()).isNull();assertThat(demo.accountNumber()).isEqualTo("0000000000");
 }
 @Test void realWebhookIdentityIsIndependentOfDemoFlag(){
  assertThat(new SePayClient("", "", "",true).reference(111)).isEqualTo("SEPAY-111");
 }
 @Test void disabledDemoNeverFallsBackToRealBankTransferForDemoStudents(){
  assertThatThrownBy(()->new SePayClient("test-key-not-real","1234567890","TESTBANK",false).createForOrder(123,100000,true)).isInstanceOf(IllegalStateException.class);
 }
}
