 // plan.js

 var order = ["A", "B", "C"];

 if (flags.skipC === true) {
   order = ["A", "B"];
 }

 JSON.stringify({
   execute: order,
   skip: []
 });