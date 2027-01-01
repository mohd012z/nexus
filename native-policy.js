/* Pure, testable chat-history admission for native inference. */
(function(root){'use strict';
function boundedMessages(messages){
 const clean=messages.filter(m=>m.role==='user'||(m.role==='assistant'&&!['error','native-error','cancelled'].includes(m.mode))).map(m=>({role:m.role,content:String(m.text||'')}));
 const last=clean.at(-1);if(!last||last.role!=='user')throw Error('Missing user message');
 const enc=new TextEncoder();if(enc.encode(last.content).length>12000)throw Error('Input too large');let total=enc.encode(last.content).length;const out=[last];
 for(let i=clean.length-2;i>=1&&out.length<9;i-=2){const a=clean[i],u=clean[i-1];if(a.role!=='assistant'||u.role!=='user')break;const n=enc.encode(a.content).length+enc.encode(u.content).length;if(total+n>18000||enc.encode(a.content).length>12000||enc.encode(u.content).length>12000)break;out.unshift(u,a);total+=n;}return out;
}
function routeIntent(mode,input,state){if(mode==='offline'||String(input||'').trim().startsWith('/'))return 'skill';if(!state?.available)return 'unavailable';return state.ready||String(state.model||'').trim()?'local':'missing';}
const api={boundedMessages,routeIntent};if(typeof module==='object'&&module.exports)module.exports=api;else root.NexusNativePolicy=api;
})(globalThis);
