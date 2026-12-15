// Resolve only the DeskLink service on a selected, bonded device.
#include <bluetooth/bluetooth.h>
#include <bluetooth/sdp.h>
#include <bluetooth/sdp_lib.h>
#include <stdio.h>
int main(int argc, char **argv) {
  bdaddr_t target;
  if (argc != 2 || str2ba(argv[1], &target)) return 1;
  sdp_session_t *session = sdp_connect(BDADDR_ANY, &target, SDP_RETRY_IF_BUSY);
  if (!session) return 2;
  const unsigned char bytes[] = {0x9d,0xb5,0x79,0x24,0xa1,0x56,0x44,0x87,0xb0,0,0xb0,0x9e,0xc5,0xe3,0x51,0x9f};
  uuid_t uuid;
  sdp_uuid128_create(&uuid,bytes);
  uint32_t range=0xffff;
  sdp_list_t *search=sdp_list_append(NULL,&uuid), *attrs=sdp_list_append(NULL,&range), *records=NULL;
  int channel=-1;
  if(!sdp_service_search_attr_req(session,search,SDP_ATTR_REQ_RANGE,attrs,&records)){
    for(sdp_list_t *r=records;r;r=r->next){
      sdp_list_t *protos=NULL;
      if(!sdp_get_access_protos(r->data,&protos)){
        channel=sdp_get_proto_port(protos,RFCOMM_UUID);
        if(channel>0 && channel<=30)break;
      }
    }
  }
  sdp_close(session);
  if(channel<1||channel>30)return 3;
  printf("%d\n",channel);
  return 0;
}
